package com.example.eduhub.enrollment.domain;

/** 수강이 확정되었음을 알리는 이벤트 (FR-09). 신청 즉시 확정(APPLIED)과 대기 승급(PROMOTED)에서 발행한다. */
public record EnrollmentConfirmedEvent(
    Long enrollmentId, Long employeeId, Long sessionId, Reason reason) {

  public enum Reason {
    APPLIED,
    PROMOTED
  }
}
