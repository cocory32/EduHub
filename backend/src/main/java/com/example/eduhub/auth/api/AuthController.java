package com.example.eduhub.auth.api;

import com.example.eduhub.auth.CurrentUser;
import com.example.eduhub.auth.api.dto.CurrentUserResponse;
import com.example.eduhub.auth.api.dto.LoginRequest;
import com.example.eduhub.auth.api.dto.LoginResponse;
import com.example.eduhub.auth.application.AuthService;
import com.example.eduhub.common.error.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 로그인과 내 정보 API (NFR-03). */
@Tag(name = "Auth", description = "로그인·내 정보")
@RestController
@RequestMapping("/api/v1")
public class AuthController {

  private final AuthService authService;

  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  @Operation(summary = "로그인", description = "사번과 비밀번호로 액세스 토큰을 발급한다")
  @ApiResponse(responseCode = "200", description = "로그인됨")
  @ApiResponse(
      responseCode = "400",
      description = "입력값 오류",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @ApiResponse(
      responseCode = "401",
      description = "사번 또는 비밀번호가 올바르지 않음",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @PostMapping("/auth/login")
  public LoginResponse login(@Valid @RequestBody LoginRequest request) {
    return LoginResponse.from(authService.login(request.employeeNo(), request.password()));
  }

  @Operation(summary = "내 정보 조회")
  @SecurityRequirement(name = "bearerAuth")
  @ApiResponse(responseCode = "200", description = "조회됨")
  @ApiResponse(
      responseCode = "401",
      description = "인증되지 않음",
      content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
  @GetMapping("/me")
  public CurrentUserResponse me(@AuthenticationPrincipal Jwt jwt) {
    return CurrentUserResponse.from(CurrentUser.from(jwt));
  }
}
