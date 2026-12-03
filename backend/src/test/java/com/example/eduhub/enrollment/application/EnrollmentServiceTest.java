package com.example.eduhub.enrollment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.course.domain.CourseSessionRepository;
import com.example.eduhub.course.domain.SessionNotFoundException;
import com.example.eduhub.enrollment.api.dto.EnrollmentResponse;
import com.example.eduhub.enrollment.domain.CancelDeadlinePassedException;
import com.example.eduhub.enrollment.domain.DuplicateEnrollmentException;
import com.example.eduhub.enrollment.domain.Enrollment;
import com.example.eduhub.enrollment.domain.EnrollmentConfirmedEvent;
import com.example.eduhub.enrollment.domain.EnrollmentNotFoundException;
import com.example.eduhub.enrollment.domain.EnrollmentRepository;
import com.example.eduhub.enrollment.domain.EnrollmentStatus;
import com.example.eduhub.enrollment.domain.InvalidEnrollmentStatusException;
import com.example.eduhub.enrollment.domain.SessionNotEnrollableException;
import com.example.eduhub.enrollment.domain.WaitlistFullException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class EnrollmentServiceTest {

  private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
  private static final LocalDate TODAY = LocalDate.of(2026, 11, 18);
  private static final Long SESSION_ID = 10L;
  private static final Long ENROLLMENT_ID = 100L;
  private static final Long ME = 1L;

  @Mock private EnrollmentRepository enrollmentRepository;
  @Mock private CourseSessionRepository courseSessionRepository;
  @Mock private ApplicationEventPublisher eventPublisher;

  private EnrollmentService service;
  private Course course;
  private CourseSession session;

  @BeforeEach
  void setUp() {
    Clock clock = Clock.fixed(TODAY.atStartOfDay(ZONE).toInstant(), ZONE);
    service =
        new EnrollmentService(enrollmentRepository, courseSessionRepository, clock, eventPublisher);
    course = new Course("Spring Boot 입문", "BACKEND", null);
    session = course.addSession(TODAY.plusDays(7), "본사 3층", 4); // 정원 4, 대기 한도 2
  }

  private void sessionLocked() {
    given(courseSessionRepository.findByIdForUpdate(SESSION_ID)).willReturn(Optional.of(session));
  }

  private void counts(long confirmed, long waiting) {
    given(
            enrollmentRepository.countBySessionIdAndStatusIn(
                SESSION_ID, EnrollmentStatus.SEAT_HOLDING))
        .willReturn(confirmed);
    if (confirmed >= session.getCapacity()) {
      given(enrollmentRepository.countBySessionIdAndStatus(SESSION_ID, EnrollmentStatus.WAITING))
          .willReturn(waiting);
    }
  }

  private void saveReturnsArgument() {
    given(enrollmentRepository.saveAndFlush(any(Enrollment.class)))
        .willAnswer(
            invocation -> {
              Enrollment saved = invocation.getArgument(0);
              ReflectionTestUtils.setField(saved, "id", ENROLLMENT_ID);
              return saved;
            });
  }

  @Test
  @DisplayName("대기 인원 한도는 정원의 50%(소수점 버림)")
  void waitlistLimit() {
    assertThat(EnrollmentService.waitlistLimit(20)).isEqualTo(10);
    assertThat(EnrollmentService.waitlistLimit(5)).isEqualTo(2);
    assertThat(EnrollmentService.waitlistLimit(1)).isZero();
  }

  @Test
  @DisplayName("FR-04: 자리가 있으면 확정되고 순번은 없다")
  void enroll_withSeat_confirmed() {
    sessionLocked();
    counts(3, 0);
    saveReturnsArgument();

    EnrollmentResponse response = service.enroll(SESSION_ID, ME);

    assertThat(response.status()).isEqualTo("CONFIRMED");
    assertThat(response.waitingNumber()).isNull();
  }

  @Test
  @DisplayName("FR-05: 정원이 차면 대기로 등록되고 순번을 알려 준다")
  void enroll_full_waitingWithNumber() {
    sessionLocked();
    counts(4, 1);
    saveReturnsArgument();

    EnrollmentResponse response = service.enroll(SESSION_ID, ME);

    assertThat(response.status()).isEqualTo("WAITING");
    assertThat(response.waitingNumber()).isEqualTo(2);
  }

  @Test
  @DisplayName("D-02: 대기 인원이 정원의 50%면 더 받지 않는다")
  void enroll_waitlistFull_throws() {
    sessionLocked();
    counts(4, 2);

    assertThatThrownBy(() -> service.enroll(SESSION_ID, ME))
        .isInstanceOf(WaitlistFullException.class);
    verify(enrollmentRepository, never()).saveAndFlush(any());
  }

  @Test
  @DisplayName("FR-04: 유니크 인덱스가 중복을 막으면 500 대신 DuplicateEnrollmentException")
  void enroll_uniqueViolation_translatedToDuplicate() {
    sessionLocked();
    counts(3, 0);
    given(enrollmentRepository.saveAndFlush(any(Enrollment.class)))
        .willThrow(new DataIntegrityViolationException("uq_enrollment_holding_session_employee"));

    assertThatThrownBy(() -> service.enroll(SESSION_ID, ME))
        .isInstanceOf(DuplicateEnrollmentException.class);
  }

  @Test
  @DisplayName("FR-04: 같은 회차에 진행 중인 신청이 있으면 중복")
  void enroll_duplicate_throws() {
    sessionLocked();
    given(
            enrollmentRepository.existsBySessionIdAndEmployeeIdAndStatusIn(
                SESSION_ID, ME, EnrollmentStatus.DUPLICATE_BLOCKING))
        .willReturn(true);

    assertThatThrownBy(() -> service.enroll(SESSION_ID, ME))
        .isInstanceOf(DuplicateEnrollmentException.class);
  }

  @Test
  @DisplayName("종료된 과정의 회차에는 신청할 수 없다")
  void enroll_closedCourse_throws() {
    course.close();
    sessionLocked();

    assertThatThrownBy(() -> service.enroll(SESSION_ID, ME))
        .isInstanceOf(SessionNotEnrollableException.class);
  }

  @Test
  @DisplayName("없는 회차에 신청하면 SessionNotFoundException")
  void enroll_missingSession_throws() {
    given(courseSessionRepository.findByIdForUpdate(SESSION_ID)).willReturn(Optional.empty());

    assertThatThrownBy(() -> service.enroll(SESSION_ID, ME))
        .isInstanceOf(SessionNotFoundException.class);
  }

  private Enrollment existing(EnrollmentStatus status, Long owner) {
    given(enrollmentRepository.findSessionIdById(ENROLLMENT_ID))
        .willReturn(Optional.of(SESSION_ID));
    sessionLocked();
    Enrollment enrollment =
        status == EnrollmentStatus.WAITING
            ? Enrollment.waiting(session, owner, Instant.EPOCH)
            : Enrollment.confirmed(session, owner, Instant.EPOCH);
    given(enrollmentRepository.findById(ENROLLMENT_ID)).willReturn(Optional.of(enrollment));
    return enrollment;
  }

  @Test
  @DisplayName("FR-06: 확정 신청을 취소하면 대기 1순위가 확정된다")
  void cancel_confirmed_promotesFirstWaiting() {
    Enrollment mine = existing(EnrollmentStatus.CONFIRMED, ME);
    Enrollment first = Enrollment.waiting(session, 2L, Instant.EPOCH);
    given(
            enrollmentRepository.findFirstBySessionIdAndStatusOrderByIdAsc(
                SESSION_ID, EnrollmentStatus.WAITING))
        .willReturn(Optional.of(first));

    EnrollmentResponse response = service.cancel(ENROLLMENT_ID, ME);

    assertThat(response.status()).isEqualTo("CANCELED");
    assertThat(mine.getCanceledAt()).isNotNull();
    assertThat(first.getStatus()).isEqualTo(EnrollmentStatus.CONFIRMED);
  }

  @Test
  @DisplayName("D-04: 과정이 종료된 뒤에도 확정 신청을 취소하면 대기 1순위가 확정된다")
  void cancel_confirmedInClosedCourse_stillPromotes() {
    existing(EnrollmentStatus.CONFIRMED, ME);
    Enrollment first = Enrollment.waiting(session, 2L, Instant.EPOCH);
    course.close();
    given(
            enrollmentRepository.findFirstBySessionIdAndStatusOrderByIdAsc(
                SESSION_ID, EnrollmentStatus.WAITING))
        .willReturn(Optional.of(first));

    service.cancel(ENROLLMENT_ID, ME);

    assertThat(first.getStatus()).isEqualTo(EnrollmentStatus.CONFIRMED);
  }

  @Test
  @DisplayName("FR-06: 대기자가 없으면 취소만 된다")
  void cancel_confirmed_noWaiting() {
    existing(EnrollmentStatus.CONFIRMED, ME);
    given(
            enrollmentRepository.findFirstBySessionIdAndStatusOrderByIdAsc(
                SESSION_ID, EnrollmentStatus.WAITING))
        .willReturn(Optional.empty());

    assertThat(service.cancel(ENROLLMENT_ID, ME).status()).isEqualTo("CANCELED");
  }

  @Test
  @DisplayName("대기 신청을 취소하면 승급은 일어나지 않는다")
  void cancel_waiting_noPromotion() {
    existing(EnrollmentStatus.WAITING, ME);

    service.cancel(ENROLLMENT_ID, ME);

    verify(enrollmentRepository, never()).findFirstBySessionIdAndStatusOrderByIdAsc(any(), any());
  }

  @Test
  @DisplayName("NFR-03: 다른 사람의 신청은 취소할 수 없고, 없는 신청과 똑같이 404로 응답한다")
  void cancel_notOwner_throws() {
    existing(EnrollmentStatus.CONFIRMED, 2L);

    assertThatThrownBy(() -> service.cancel(ENROLLMENT_ID, ME))
        .isInstanceOf(EnrollmentNotFoundException.class);
  }

  @Test
  @DisplayName("NFR-03: 다른 사람의 신청은 조회할 수 없고, 없는 신청과 똑같이 404로 응답한다")
  void get_notOwner_throws() {
    Enrollment other = Enrollment.confirmed(session, 2L, Instant.EPOCH);
    given(enrollmentRepository.findById(ENROLLMENT_ID)).willReturn(Optional.of(other));

    assertThatThrownBy(() -> service.get(ENROLLMENT_ID, ME))
        .isInstanceOf(EnrollmentNotFoundException.class);
  }

  @Test
  @DisplayName("D-01: 회차 시작 1일 전까지는 취소할 수 있다")
  void cancel_dayBeforeStart_allowed() {
    session = course.addSession(TODAY.plusDays(1), "본사 3층", 4);
    existing(EnrollmentStatus.WAITING, ME);

    assertThat(service.cancel(ENROLLMENT_ID, ME).status()).isEqualTo("CANCELED");
  }

  @Test
  @DisplayName("D-01: 회차 시작 당일에는 취소할 수 없다")
  void cancel_onStartDay_throws() {
    session = course.addSession(TODAY, "본사 3층", 4);
    existing(EnrollmentStatus.CONFIRMED, ME);

    assertThatThrownBy(() -> service.cancel(ENROLLMENT_ID, ME))
        .isInstanceOf(CancelDeadlinePassedException.class);
  }

  @Test
  @DisplayName("이미 취소한 신청은 다시 취소할 수 없다")
  void cancel_twice_throws() {
    existing(EnrollmentStatus.WAITING, ME).cancel(Instant.EPOCH);

    assertThatThrownBy(() -> service.cancel(ENROLLMENT_ID, ME))
        .isInstanceOf(InvalidEnrollmentStatusException.class);
  }

  @Test
  @DisplayName("FR-09: 확정되면 APPLIED 이벤트를 1번 발행한다")
  void enroll_confirmed_publishesApplied() {
    sessionLocked();
    counts(3, 0);
    saveReturnsArgument();

    service.enroll(SESSION_ID, ME);

    ArgumentCaptor<EnrollmentConfirmedEvent> captor =
        ArgumentCaptor.forClass(EnrollmentConfirmedEvent.class);
    verify(eventPublisher, times(1)).publishEvent(captor.capture());
    EnrollmentConfirmedEvent event = captor.getValue();
    assertThat(event.enrollmentId()).isEqualTo(ENROLLMENT_ID);
    assertThat(event.employeeId()).isEqualTo(ME);
    assertThat(event.sessionId()).isEqualTo(SESSION_ID);
    assertThat(event.reason()).isEqualTo(EnrollmentConfirmedEvent.Reason.APPLIED);
  }

  @Test
  @DisplayName("FR-09: 대기로 등록되면 이벤트를 발행하지 않는다")
  void enroll_waiting_noEvent() {
    sessionLocked();
    counts(4, 1);
    saveReturnsArgument();

    service.enroll(SESSION_ID, ME);

    verify(eventPublisher, never()).publishEvent(any(Object.class));
  }

  @Test
  @DisplayName("FR-09: 확정 취소로 승급하면 대기자의 PROMOTED 이벤트를 1번 발행한다")
  void cancel_confirmed_publishesPromoted() {
    existing(EnrollmentStatus.CONFIRMED, ME);
    Enrollment first = Enrollment.waiting(session, 2L, Instant.EPOCH);
    ReflectionTestUtils.setField(first, "id", 200L);
    given(
            enrollmentRepository.findFirstBySessionIdAndStatusOrderByIdAsc(
                SESSION_ID, EnrollmentStatus.WAITING))
        .willReturn(Optional.of(first));

    service.cancel(ENROLLMENT_ID, ME);

    ArgumentCaptor<EnrollmentConfirmedEvent> captor =
        ArgumentCaptor.forClass(EnrollmentConfirmedEvent.class);
    verify(eventPublisher, times(1)).publishEvent(captor.capture());
    EnrollmentConfirmedEvent event = captor.getValue();
    assertThat(event.enrollmentId()).isEqualTo(200L);
    assertThat(event.employeeId()).isEqualTo(2L);
    assertThat(event.sessionId()).isEqualTo(SESSION_ID);
    assertThat(event.reason()).isEqualTo(EnrollmentConfirmedEvent.Reason.PROMOTED);
  }

  @Test
  @DisplayName("FR-09: 대기 신청을 취소하면 이벤트를 발행하지 않는다")
  void cancel_waiting_noEvent() {
    existing(EnrollmentStatus.WAITING, ME);

    service.cancel(ENROLLMENT_ID, ME);

    verify(eventPublisher, never()).publishEvent(any(Object.class));
  }

  @Test
  @DisplayName("FR-09: 대기자 없는 확정 취소는 이벤트를 발행하지 않는다")
  void cancel_confirmedNoWaiting_noEvent() {
    existing(EnrollmentStatus.CONFIRMED, ME);
    given(
            enrollmentRepository.findFirstBySessionIdAndStatusOrderByIdAsc(
                SESSION_ID, EnrollmentStatus.WAITING))
        .willReturn(Optional.empty());

    service.cancel(ENROLLMENT_ID, ME);

    verify(eventPublisher, never()).publishEvent(any(Object.class));
  }

  @Test
  @DisplayName("FR-09: 대기 한도 초과면 이벤트를 발행하지 않는다")
  void enroll_waitlistFull_noEvent() {
    sessionLocked();
    counts(4, 2);

    assertThatThrownBy(() -> service.enroll(SESSION_ID, ME))
        .isInstanceOf(WaitlistFullException.class);

    verify(eventPublisher, never()).publishEvent(any(Object.class));
  }

  @Test
  @DisplayName("FR-09: 중복 검사에 걸리면 이벤트를 발행하지 않는다")
  void enroll_duplicate_noEvent() {
    sessionLocked();
    given(
            enrollmentRepository.existsBySessionIdAndEmployeeIdAndStatusIn(
                SESSION_ID, ME, EnrollmentStatus.DUPLICATE_BLOCKING))
        .willReturn(true);

    assertThatThrownBy(() -> service.enroll(SESSION_ID, ME))
        .isInstanceOf(DuplicateEnrollmentException.class);

    verify(eventPublisher, never()).publishEvent(any(Object.class));
  }

  @Test
  @DisplayName("FR-09: saveAndFlush 유니크 위반이면 이벤트를 발행하지 않는다")
  void enroll_uniqueViolation_noEvent() {
    sessionLocked();
    counts(3, 0);
    given(enrollmentRepository.saveAndFlush(any(Enrollment.class)))
        .willThrow(new DataIntegrityViolationException("uq_enrollment_holding_session_employee"));

    assertThatThrownBy(() -> service.enroll(SESSION_ID, ME))
        .isInstanceOf(DuplicateEnrollmentException.class);

    verify(eventPublisher, never()).publishEvent(any(Object.class));
  }

  @Test
  @DisplayName("FR-09: 취소 마감이 지나면 이벤트를 발행하지 않는다")
  void cancel_deadlinePassed_noEvent() {
    session = course.addSession(TODAY, "본사 3층", 4);
    existing(EnrollmentStatus.CONFIRMED, ME);

    assertThatThrownBy(() -> service.cancel(ENROLLMENT_ID, ME))
        .isInstanceOf(CancelDeadlinePassedException.class);

    verify(eventPublisher, never()).publishEvent(any(Object.class));
  }
}
