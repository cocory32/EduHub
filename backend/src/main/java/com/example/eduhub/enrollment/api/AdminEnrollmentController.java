package com.example.eduhub.enrollment.api;

import com.example.eduhub.common.error.ErrorResponse;
import com.example.eduhub.enrollment.api.dto.CompletionRequest;
import com.example.eduhub.enrollment.api.dto.CompletionResult;
import com.example.eduhub.enrollment.api.dto.RosterResponse;
import com.example.eduhub.enrollment.application.RosterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 관리자용 회차 명단·수료 처리 API (FR-08). ADMIN만 접근한다 (D-03). */
@Tag(name = "Admin Enrollment", description = "회차 명단·수료 처리 (관리자)")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/admin/sessions/{sessionId}")
public class AdminEnrollmentController {

  private final RosterService rosterService;

  public AdminEnrollmentController(RosterService rosterService) {
    this.rosterService = rosterService;
  }

  @Operation(summary = "회차 명단", description = "확정자(수료 포함)와 대기자(대기 순번 순)를 사번·이름과 함께 돌려준다")
  @ApiResponse(responseCode = "200", description = "조회 성공")
  @ApiResponse(
      responseCode = "401",
      description = "토큰이 없거나 유효하지 않음",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "403",
      description = "관리자가 아님",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = "회차가 없음",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @GetMapping("/roster")
  public RosterResponse roster(@PathVariable Long sessionId) {
    return rosterService.roster(sessionId);
  }

  @Operation(
      summary = "수료 처리",
      description = "회차 시작일 당일부터 확정 신청을 수료 처리한다. 처리할 수 없는 사원은 사유와 함께 failed로 돌려주고 나머지만 처리한다")
  @ApiResponse(responseCode = "200", description = "처리 결과(일부 실패 포함)")
  @ApiResponse(
      responseCode = "400",
      description = "employeeIds가 비었거나, null 항목이 있거나, 200명을 넘음",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "401",
      description = "토큰이 없거나 유효하지 않음",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "403",
      description = "관리자가 아님",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "404",
      description = "회차가 없음",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "409",
      description = "회차 시작일 전",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @PostMapping("/completions")
  public CompletionResult complete(
      @PathVariable Long sessionId, @Valid @RequestBody CompletionRequest request) {
    return rosterService.complete(sessionId, request.employeeIds());
  }
}
