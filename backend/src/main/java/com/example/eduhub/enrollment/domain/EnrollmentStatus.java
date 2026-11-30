package com.example.eduhub.enrollment.domain;

import java.util.Set;

/** 신청 상태. CONFIRMED와 WAITING이 진행 중인 신청이다. */
public enum EnrollmentStatus {
  CONFIRMED,
  WAITING,
  CANCELED,
  COMPLETED;

  public static final Set<EnrollmentStatus> ACTIVE = Set.of(CONFIRMED, WAITING);

  /** 정원을 차지하는 상태. 수료한 신청도 자리를 비우지 않는다 (D-09). */
  public static final Set<EnrollmentStatus> SEAT_HOLDING = Set.of(CONFIRMED, COMPLETED);

  /** 같은 회차 재신청을 막는 상태. 수료자도 다시 신청할 수 없다 (D-09). */
  public static final Set<EnrollmentStatus> DUPLICATE_BLOCKING =
      Set.of(CONFIRMED, WAITING, COMPLETED);

  public boolean isActive() {
    return ACTIVE.contains(this);
  }
}
