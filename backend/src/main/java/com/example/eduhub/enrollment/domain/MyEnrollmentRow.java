package com.example.eduhub.enrollment.domain;

import java.time.Instant;
import java.time.LocalDate;

/** FR-07 조회 projection. 과정·회차·대기 순번(rank)을 쿼리 한 번으로 읽는다. 순번은 대기 상태일 때만 의미가 있다. */
public record MyEnrollmentRow(
    Long enrollmentId,
    Long sessionId,
    String courseTitle,
    LocalDate startDate,
    String place,
    EnrollmentStatus status,
    Long waitingRank,
    Instant createdAt) {}
