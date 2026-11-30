package com.example.eduhub.auth.api.dto;

import com.example.eduhub.auth.CurrentUser;
import com.example.eduhub.employee.domain.Employee.Role;

public record CurrentUserResponse(Long employeeId, String name, Role role) {

  public static CurrentUserResponse from(CurrentUser user) {
    return new CurrentUserResponse(user.employeeId(), user.name(), user.role());
  }
}
