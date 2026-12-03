package com.example.eduhub.enrollment.api.dto;

import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import com.example.eduhub.enrollment.domain.MyEnrollmentRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;

/** 내 신청 내역 한 건 (FR-07). */
public record MyEnrollmentResponse(
    @Schema(description = "신청 ID", example = "100") Long enrollmentId,
    @Schema(description = "회차 ID", example = "10") Long sessionId,
    @Schema(description = "과정 제목", example = "Spring Boot 입문") String courseTitle,
    @Schema(description = "회차 시작일", example = "2026-12-15") LocalDate startDate,
    @Schema(description = "회차 장소", example = "본관 3층") String place,
    @Schema(description = "CONFIRMED, WAITING, CANCELED, COMPLETED", example = "WAITING")
        String status,
    @Schema(description = "대기 순번(1부터). 대기 상태가 아니면 null", example = "2", nullable = true)
        Integer waitingNumber,
    @Schema(description = "신청 일시") Instant createdAt) {

  public static MyEnrollmentResponse from(MyEnrollmentRow row) {
    Integer waitingNumber =
        row.status() == EnrollmentStatus.WAITING && row.waitingRank() != null
            ? row.waitingRank().intValue()
            : null;
    return new MyEnrollmentResponse(
        row.enrollmentId(),
        row.sessionId(),
        row.courseTitle(),
        row.startDate(),
        row.place(),
        row.status().name(),
        waitingNumber,
        row.createdAt());
  }
}
