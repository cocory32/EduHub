package com.example.eduhub.auth.api.dto;

import com.example.eduhub.auth.application.AuthService.LoginResult;

public record LoginResponse(String accessToken, long expiresIn, CurrentUserResponse user) {

  public static LoginResponse from(LoginResult result) {
    return new LoginResponse(
        result.token(), result.expiresIn(), CurrentUserResponse.from(result.user()));
  }
}
