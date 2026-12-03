package com.example.eduhub.auth.config;

import com.example.eduhub.common.error.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/** 인증 실패(401)와 권한 부족(403)을 ErrorResponse JSON으로 응답한다. */
@Component
public class RestAuthErrorHandlers {

  private final ObjectMapper objectMapper;

  public RestAuthErrorHandlers(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public AuthenticationEntryPoint authenticationEntryPoint() {
    return (request, response, ex) ->
        write(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHENTICATED", "인증이 필요합니다.");
  }

  public AccessDeniedHandler accessDeniedHandler() {
    return (request, response, ex) ->
        write(response, HttpServletResponse.SC_FORBIDDEN, "FORBIDDEN", "접근 권한이 없습니다.");
  }

  private void write(HttpServletResponse response, int status, String code, String message)
      throws IOException {
    response.setStatus(status);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    objectMapper.writeValue(response.getWriter(), new ErrorResponse(code, message));
  }
}
