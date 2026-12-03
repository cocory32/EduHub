package com.example.eduhub.notification.domain;

import com.example.eduhub.enrollment.domain.EnrollmentConfirmedEvent;

/** 알림 종류. 신청 확정과 대기 승급만 알린다 (FR-09). */
public enum NotificationType {
  ENROLLMENT_CONFIRMED,
  WAITLIST_PROMOTED;

  public static NotificationType from(EnrollmentConfirmedEvent.Reason reason) {
    return switch (reason) {
      case APPLIED -> ENROLLMENT_CONFIRMED;
      case PROMOTED -> WAITLIST_PROMOTED;
    };
  }
}
