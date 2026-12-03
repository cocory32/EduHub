package com.example.eduhub.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.course.domain.CourseSessionRepository;
import com.example.eduhub.enrollment.domain.EnrollmentConfirmedEvent;
import com.example.eduhub.enrollment.domain.EnrollmentConfirmedEvent.Reason;
import com.example.eduhub.notification.domain.Notification;
import com.example.eduhub.notification.domain.NotificationRepository;
import com.example.eduhub.notification.domain.NotificationType;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

class NotificationListenerTest {

  private static final Long SESSION_ID = 7L;

  private final NotificationRepository notificationRepository = mock(NotificationRepository.class);
  private final CourseSessionRepository courseSessionRepository =
      mock(CourseSessionRepository.class);
  private final PlatformTransactionManager transactionManager =
      mock(PlatformTransactionManager.class);
  private NotificationListener listener;

  @BeforeEach
  void setUp() {
    when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    Clock clock = Clock.fixed(Instant.parse("2026-12-03T00:00:00Z"), ZoneId.of("Asia/Seoul"));
    listener =
        new NotificationListener(
            notificationRepository, courseSessionRepository, clock, transactionManager);
  }

  private void givenSessionWithTitle(String title) {
    Course course = mock(Course.class);
    when(course.getTitle()).thenReturn(title);
    CourseSession session = mock(CourseSession.class);
    when(session.getCourse()).thenReturn(course);
    when(session.getStartDate()).thenReturn(LocalDate.of(2027, 1, 10));
    when(courseSessionRepository.findById(SESSION_ID)).thenReturn(Optional.of(session));
  }

  private static EnrollmentConfirmedEvent event(Reason reason) {
    return new EnrollmentConfirmedEvent(11L, 22L, SESSION_ID, reason);
  }

  private String savedMessage() {
    ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
    verify(notificationRepository).saveAndFlush(captor.capture());
    return captor.getValue().getMessage();
  }

  @Test
  @DisplayName("저장이 유니크 위반으로 실패해도 on()은 예외 없이 반환한다")
  void saveFailure_isSwallowed() {
    givenSessionWithTitle("과정");
    when(notificationRepository.saveAndFlush(any()))
        .thenThrow(new DataIntegrityViolationException("dup"));

    assertThatCode(() -> listener.on(event(Reason.APPLIED))).doesNotThrowAnyException();
  }

  @Test
  @DisplayName("회차가 없으면 저장하지 않고 반환한다")
  void sessionMissing_noSave() {
    when(courseSessionRepository.findById(SESSION_ID)).thenReturn(Optional.empty());

    assertThatCode(() -> listener.on(event(Reason.APPLIED))).doesNotThrowAnyException();

    verify(notificationRepository, never()).saveAndFlush(any());
  }

  @Test
  @DisplayName("확정 알림의 타입과 문구")
  void confirmedMessage() {
    givenSessionWithTitle("스프링 입문");

    listener.on(event(Reason.APPLIED));

    ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
    verify(notificationRepository).saveAndFlush(captor.capture());
    Notification saved = captor.getValue();
    assertThat(saved.getType()).isEqualTo(NotificationType.ENROLLMENT_CONFIRMED);
    assertThat(saved.getEmployeeId()).isEqualTo(22L);
    assertThat(saved.getEnrollmentId()).isEqualTo(11L);
    assertThat(saved.getMessage()).isEqualTo("'스프링 입문' 2027-01-10 회차 수강 신청이 확정되었습니다.");
  }

  @Test
  @DisplayName("승급 알림의 문구")
  void promotedMessage() {
    givenSessionWithTitle("스프링 입문");

    listener.on(event(Reason.PROMOTED));

    assertThat(savedMessage()).isEqualTo("'스프링 입문' 2027-01-10 회차 대기에서 확정으로 바뀌었습니다.");
  }

  @Test
  @DisplayName("과정명 150자는 그대로 쓴다")
  void title150_unchanged() {
    String title = "가".repeat(150);
    givenSessionWithTitle(title);

    listener.on(event(Reason.APPLIED));

    String message = savedMessage();
    assertThat(message).contains("'" + title + "'").doesNotContain("…");
    assertThat(message.codePointCount(0, message.length())).isLessThanOrEqualTo(200);
  }

  @Test
  @DisplayName("과정명 151자는 150자 + 말줄임표로 줄이고, 확정·승급 모두 200자 이하다")
  void title151_truncated() {
    givenSessionWithTitle("가".repeat(151));
    listener.on(event(Reason.APPLIED));
    String confirmed = savedMessage();

    assertThat(confirmed).contains("'" + "가".repeat(150) + "…'");
    assertThat(confirmed.codePointCount(0, confirmed.length())).isLessThanOrEqualTo(200);
  }

  @Test
  @DisplayName("승급 문구도 긴 과정명(200자)에서 200자 이하다")
  void promotedLongTitle_within200() {
    givenSessionWithTitle("가".repeat(200));

    listener.on(event(Reason.PROMOTED));

    String message = savedMessage();
    assertThat(message).contains("…");
    assertThat(message.codePointCount(0, message.length())).isLessThanOrEqualTo(200);
  }

  @Test
  @DisplayName("서로게이트 쌍(이모지)을 중간에서 자르지 않는다")
  void truncation_keepsSurrogatePairs() {
    // 이모지 151개: 코드포인트 151, char 302
    String title = "😀".repeat(151);
    givenSessionWithTitle(title);

    listener.on(event(Reason.APPLIED));

    String message = savedMessage();
    assertThat(message).contains("'" + "😀".repeat(150) + "…'");
    // 깨진 서로게이트(짝 없는 high/low surrogate)가 없다
    for (int i = 0; i < message.length(); i++) {
      char c = message.charAt(i);
      if (Character.isHighSurrogate(c)) {
        assertThat(Character.isLowSurrogate(message.charAt(i + 1))).isTrue();
        i++;
      } else {
        assertThat(Character.isLowSurrogate(c)).isFalse();
      }
    }
    assertThat(message.codePointCount(0, message.length())).isLessThanOrEqualTo(200);
  }
}
