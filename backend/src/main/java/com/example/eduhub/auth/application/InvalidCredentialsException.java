package com.example.eduhub.auth.application;

import com.example.eduhub.common.error.BusinessException;
import org.springframework.http.HttpStatus;

/** 사번 또는 비밀번호 불일치. 원인을 구분하지 않는다. */
public class InvalidCredentialsException extends BusinessException {

  public InvalidCredentialsException() {
    super(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "사번 또는 비밀번호가 올바르지 않습니다");
  }
}
