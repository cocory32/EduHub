package com.example.eduhub.enrollment.api.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import com.example.eduhub.enrollment.domain.MyEnrollmentRow;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MyEnrollmentResponseTest {

  private static MyEnrollmentRow row(EnrollmentStatus status, Long rank) {
    return new MyEnrollmentRow(
        1L,
        2L,
        "과정",
        LocalDate.of(2026, 12, 15),
        "본관",
        status,
        rank,
        Instant.parse("2026-11-30T00:00:00Z"));
  }

  @Test
  @DisplayName("대기 상태면 rank를 순번으로 쓰고 나머지 필드를 옮긴다")
  void from_waiting_hasNumber() {
    MyEnrollmentResponse r = MyEnrollmentResponse.from(row(EnrollmentStatus.WAITING, 3L));

    assertThat(r.waitingNumber()).isEqualTo(3);
    assertThat(r.status()).isEqualTo("WAITING");
    assertThat(r.enrollmentId()).isEqualTo(1L);
    assertThat(r.sessionId()).isEqualTo(2L);
    assertThat(r.courseTitle()).isEqualTo("과정");
    assertThat(r.startDate()).isEqualTo(LocalDate.of(2026, 12, 15));
    assertThat(r.place()).isEqualTo("본관");
    assertThat(r.createdAt()).isEqualTo(Instant.parse("2026-11-30T00:00:00Z"));
  }

  @Test
  @DisplayName("대기가 아니면 rank가 있어도 순번은 null")
  void from_notWaiting_nullNumber() {
    for (EnrollmentStatus status :
        new EnrollmentStatus[] {
          EnrollmentStatus.CONFIRMED, EnrollmentStatus.CANCELED, EnrollmentStatus.COMPLETED
        }) {
      assertThat(MyEnrollmentResponse.from(row(status, 5L)).waitingNumber()).isNull();
    }
  }
}
