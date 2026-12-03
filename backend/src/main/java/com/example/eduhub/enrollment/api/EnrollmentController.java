package com.example.eduhub.enrollment.api;

import com.example.eduhub.auth.CurrentUser;
import com.example.eduhub.common.error.ErrorResponse;
import com.example.eduhub.enrollment.api.dto.EnrollmentResponse;
import com.example.eduhub.enrollment.api.dto.MyEnrollmentResponse;
import com.example.eduhub.enrollment.application.EnrollmentService;
import com.example.eduhub.enrollment.application.MyEnrollmentQueryService;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 수강 신청 API (FR-04~06). 신청자는 JWT의 sub(= employee.id, 사번 문자열이 아님)로 식별한다.
 *
 * <p>주의: 인증 도입 전 X-Employee-Id 헤더로 만든 dev 신청 데이터는 employee.id와 맞지 않으므로 정리해야 한다.
 */
@Tag(name = "Enrollment", description = "수강 신청·대기·취소")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1")
public class EnrollmentController {

  private final EnrollmentService enrollmentService;

  private final MyEnrollmentQueryService myEnrollmentQueryService;

  public EnrollmentController(
      EnrollmentService enrollmentService, MyEnrollmentQueryService myEnrollmentQueryService) {
    this.enrollmentService = enrollmentService;
    this.myEnrollmentQueryService = myEnrollmentQueryService;
  }

  @Operation(
      summary = "내 신청 내역",
      description = "로그인한 사원의 신청을 최근 신청순으로 돌려준다. status를 주면 그 상태만, 생략하면 전체. 대기 상태면 대기 순번을 포함한다")
  @ApiResponse(responseCode = "200", description = "조회 성공")
  @ApiResponse(
      responseCode = "400",
      description = "status가 CONFIRMED, WAITING, CANCELED, COMPLETED 중 하나가 아님",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "401",
      description = "토큰이 없거나 유효하지 않음",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @GetMapping("/me/enrollments")
  public List<MyEnrollmentResponse> getMyEnrollments(
      @RequestParam(required = false) EnrollmentStatus status, @AuthenticationPrincipal Jwt jwt) {
    return myEnrollmentQueryService.find(CurrentUser.from(jwt).employeeId(), status);
  }

  @Operation(
      summary = "수강 신청",
      description = "자리가 있으면 CONFIRMED, 정원이 찼으면 WAITING과 대기 순번을 돌려준다. 대기는 정원의 50%까지 받는다")
  @ApiResponse(responseCode = "201", description = "신청됨(확정 또는 대기)")
  @ApiResponse(
      responseCode = "401",
      description = "토큰이 없거나 유효하지 않음",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = "회차가 없음",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "409",
      description = "중복 신청, 종료된 회차, 대기 인원 초과",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @PostMapping("/sessions/{sessionId}/enrollments")
  @ResponseStatus(HttpStatus.CREATED)
  public EnrollmentResponse enroll(@PathVariable Long sessionId, @AuthenticationPrincipal Jwt jwt) {
    return enrollmentService.enroll(sessionId, CurrentUser.from(jwt).employeeId());
  }

  @Operation(summary = "신청 조회", description = "본인 신청의 상태와 현재 대기 순번을 조회한다")
  @ApiResponse(responseCode = "200", description = "조회 성공")
  @ApiResponse(
      responseCode = "401",
      description = "토큰이 없거나 유효하지 않음",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = "신청이 없거나 본인 신청이 아님",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @GetMapping("/enrollments/{id}")
  public EnrollmentResponse getEnrollment(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
    return enrollmentService.get(id, CurrentUser.from(jwt).employeeId());
  }

  @Operation(
      summary = "신청 취소",
      description = "회차 시작 1일 전까지 취소할 수 있다. 확정 신청을 취소하면 대기 1순위가 자동으로 확정된다")
  @ApiResponse(responseCode = "200", description = "취소됨")
  @ApiResponse(
      responseCode = "401",
      description = "토큰이 없거나 유효하지 않음",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = "신청이 없거나 본인 신청이 아님",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "409",
      description = "취소 기한 지남, 이미 취소·수료된 신청",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @PostMapping("/enrollments/{id}/cancel")
  public EnrollmentResponse cancel(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
    return enrollmentService.cancel(id, CurrentUser.from(jwt).employeeId());
  }
}
