package com.example.eduhub.auth;

import com.example.eduhub.employee.domain.Employee.Role;
import org.springframework.security.oauth2.jwt.Jwt;

/** 토큰에서 꺼낸 현재 사용자. */
public record CurrentUser(Long employeeId, String name, Role role) {

  public static CurrentUser from(Jwt jwt) {
    return new CurrentUser(
        Long.valueOf(jwt.getSubject()),
        jwt.getClaimAsString("name"),
        Role.valueOf(jwt.getClaimAsString("role")));
  }

  public boolean isAdmin() {
    return role == Role.ADMIN;
  }
}
