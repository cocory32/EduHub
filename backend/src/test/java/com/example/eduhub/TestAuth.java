package com.example.eduhub;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** 컨트롤러 테스트용 JWT 인증 헬퍼. */
public final class TestAuth {

  private TestAuth() {}

  public static RequestPostProcessor as(Long employeeId, String role) {
    return jwt()
        .jwt(j -> j.subject(String.valueOf(employeeId)).claim("role", role))
        .authorities(new SimpleGrantedAuthority("ROLE_" + role));
  }
}
