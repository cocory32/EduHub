package com.example.eduhub.enrollment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.course.domain.CourseSessionRepository;
import com.example.eduhub.course.domain.SessionNotFoundException;
import com.example.eduhub.enrollment.api.dto.CompletionResult;
import com.example.eduhub.enrollment.api.dto.RosterResponse;
import com.example.eduhub.enrollment.domain.CompletionNotStartedException;
import com.example.eduhub.enrollment.domain.Enrollment;
import com.example.eduhub.enrollment.domain.EnrollmentRepository;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import com.example.eduhub.enrollment.domain.RosterRow;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RosterServiceTest {

  private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
  private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
  private static final Long SESSION_ID = 10L;

  @Mock private EnrollmentRepository enrollmentRepository;
  @Mock private CourseSessionRepository courseSessionRepository;

  private RosterService service;
  private CourseSession session;

  @BeforeEach
  void setUp() {
    Clock clock = Clock.fixed(TODAY.atStartOfDay(ZONE).toInstant(), ZONE);
    service = new RosterService(enrollmentRepository, courseSessionRepository, clock);
    session = new Course("Spring Boot 입문", "BACKEND", null).addSession(TODAY, "본관", 4);
  }

  private Enrollment enrollment(Long employeeId, EnrollmentStatus status) {
    Instant now = Instant.EPOCH;
    return switch (status) {
      case CONFIRMED -> Enrollment.confirmed(session, employeeId, now);
      case WAITING -> Enrollment.waiting(session, employeeId, now);
      case CANCELED -> {
        Enrollment e = Enrollment.confirmed(session, employeeId, now);
        e.cancel(now);
        yield e;
      }
      case COMPLETED -> {
        Enrollment e = Enrollment.confirmed(session, employeeId, now);
        e.complete();
        yield e;
      }
    };
  }

  private void locked() {
    given(courseSessionRepository.findByIdForUpdate(SESSION_ID)).willReturn(Optional.of(session));
  }

  @Test
  @DisplayName("수료: CONFIRMED만 처리하고 나머지는 사유와 함께 돌려준다")
  void complete_partial() {
    locked();
    Enrollment confirmed = enrollment(1L, EnrollmentStatus.CONFIRMED);
    given(
            enrollmentRepository.findBySessionIdAndEmployeeIdIn(
                SESSION_ID, Set.of(1L, 2L, 3L, 4L, 5L)))
        .willReturn(
            List.of(
                confirmed,
                enrollment(2L, EnrollmentStatus.WAITING),
                enrollment(3L, EnrollmentStatus.CANCELED),
                enrollment(4L, EnrollmentStatus.COMPLETED)));

    CompletionResult result = service.complete(SESSION_ID, List.of(1L, 2L, 3L, 4L, 5L, 1L));

    // 같은 회차의 취소·승급과 직렬화하려면 반드시 회차 락을 잡아야 한다 (NFR-01)
    verify(courseSessionRepository).findByIdForUpdate(SESSION_ID);

    assertThat(confirmed.getStatus()).isEqualTo(EnrollmentStatus.COMPLETED);
    assertThat(result.completed()).containsExactly(1L);
    assertThat(result.failed())
        .extracting(f -> f.employeeId() + ":" + f.reason())
        .containsExactly("2:대기 중인 신청", "3:취소된 신청", "4:이미 수료 처리됨", "5:이 회차 신청 내역 없음");
  }

  @Test
  @DisplayName("수료: 같은 사원의 취소 이력과 확정 신청이 함께 있으면 확정 신청을 처리한다")
  void complete_prefersConfirmedOverCanceled() {
    locked();
    Enrollment canceled = enrollment(1L, EnrollmentStatus.CANCELED);
    Enrollment confirmed = enrollment(1L, EnrollmentStatus.CONFIRMED);
    given(enrollmentRepository.findBySessionIdAndEmployeeIdIn(SESSION_ID, Set.of(1L)))
        .willReturn(List.of(canceled, confirmed));

    CompletionResult result = service.complete(SESSION_ID, List.of(1L));

    assertThat(result.completed()).containsExactly(1L);
    assertThat(result.failed()).isEmpty();
    assertThat(confirmed.getStatus()).isEqualTo(EnrollmentStatus.COMPLETED);
  }

  @Test
  @DisplayName("수료: 시작일 당일부터 가능하고 그 전이면 409")
  void complete_beforeStart_throws() {
    session = new Course("과정", "BACKEND", null).addSession(TODAY.plusDays(1), "본관", 4);
    locked();

    assertThatThrownBy(() -> service.complete(SESSION_ID, List.of(1L)))
        .isInstanceOf(CompletionNotStartedException.class);
    verify(enrollmentRepository, never()).findBySessionIdAndEmployeeIdIn(SESSION_ID, Set.of(1L));
  }

  @Test
  @DisplayName("수료: 없는 회차는 SessionNotFoundException")
  void complete_unknownSession() {
    given(courseSessionRepository.findByIdForUpdate(SESSION_ID)).willReturn(Optional.empty());

    assertThatThrownBy(() -> service.complete(SESSION_ID, List.of(1L)))
        .isInstanceOf(SessionNotFoundException.class);
  }

  @Test
  @DisplayName("명단: 확정·수료는 confirmed, 대기는 1부터 순번을 붙인다")
  void roster_splitsAndNumbers() {
    given(courseSessionRepository.findById(SESSION_ID)).willReturn(Optional.of(session));
    given(enrollmentRepository.findRoster(eq(SESSION_ID), anyCollection()))
        .willReturn(
            List.of(
                new RosterRow(1L, 11L, "A1", "가", EnrollmentStatus.CONFIRMED),
                new RosterRow(2L, 12L, "A2", "나", EnrollmentStatus.COMPLETED),
                new RosterRow(3L, 13L, "A3", "다", EnrollmentStatus.WAITING),
                new RosterRow(4L, 14L, "A4", "라", EnrollmentStatus.WAITING)));

    RosterResponse response = service.roster(SESSION_ID);

    assertThat(response.courseTitle()).isEqualTo("Spring Boot 입문");
    assertThat(response.capacity()).isEqualTo(4);
    assertThat(response.confirmed()).extracting("status").containsExactly("CONFIRMED", "COMPLETED");
    assertThat(response.waiting()).extracting("waitingNumber").containsExactly(1, 2);
    assertThat(response.waiting()).extracting("employeeNo").containsExactly("A3", "A4");
  }

  @Test
  @DisplayName("명단: 없는 회차는 SessionNotFoundException")
  void roster_unknownSession() {
    given(courseSessionRepository.findById(SESSION_ID)).willReturn(Optional.empty());

    assertThatThrownBy(() -> service.roster(SESSION_ID))
        .isInstanceOf(SessionNotFoundException.class);
  }
}
