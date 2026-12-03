package com.example.eduhub.enrollment.domain;

import com.example.eduhub.common.error.BusinessException;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;

/** 회차 시작일 전에 수료 처리를 요청할 때. 409로 응답한다 (FR-08, D-05). */
public class CompletionNotStartedException extends BusinessException {

  public CompletionNotStartedException(Long sessionId, LocalDate startDate) {
    super(
        HttpStatus.CONFLICT,
        "COMPLETION_NOT_STARTED",
        "회차 시작일(" + startDate + ") 전에는 수료 처리할 수 없습니다: " + sessionId);
  }
}
