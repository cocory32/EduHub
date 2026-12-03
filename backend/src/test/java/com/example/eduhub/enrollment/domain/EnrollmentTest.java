package com.example.eduhub.enrollment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.domain.CourseSession;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EnrollmentTest {

  private final CourseSession session =
      new Course("과정", "BACKEND", null).addSession(LocalDate.of(2026, 12, 15), "본관", 4);

  @Test
  @DisplayName("complete(): 확정 신청은 수료가 된다")
  void complete_confirmed() {
    Enrollment e = Enrollment.confirmed(session, 1L, Instant.EPOCH);

    e.complete();

    assertThat(e.getStatus()).isEqualTo(EnrollmentStatus.COMPLETED);
  }

  @Test
  @DisplayName("complete(): 대기·취소·이미 수료는 InvalidEnrollmentStatusException")
  void complete_otherStatuses_throw() {
    Enrollment waiting = Enrollment.waiting(session, 1L, Instant.EPOCH);
    Enrollment canceled = Enrollment.confirmed(session, 2L, Instant.EPOCH);
    canceled.cancel(Instant.EPOCH);
    Enrollment completed = Enrollment.confirmed(session, 3L, Instant.EPOCH);
    completed.complete();

    assertThatThrownBy(waiting::complete).isInstanceOf(InvalidEnrollmentStatusException.class);
    assertThatThrownBy(canceled::complete).isInstanceOf(InvalidEnrollmentStatusException.class);
    assertThatThrownBy(completed::complete).isInstanceOf(InvalidEnrollmentStatusException.class);
    assertThat(waiting.getStatus()).isEqualTo(EnrollmentStatus.WAITING);
  }
}
