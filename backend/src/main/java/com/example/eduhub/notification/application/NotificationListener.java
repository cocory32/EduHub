package com.example.eduhub.notification.application;

import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.course.domain.CourseSessionRepository;
import com.example.eduhub.enrollment.domain.EnrollmentConfirmedEvent;
import com.example.eduhub.notification.domain.Notification;
import com.example.eduhub.notification.domain.NotificationRepository;
import com.example.eduhub.notification.domain.NotificationType;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 신청 확정·대기 승급 알림을 기록한다 (FR-09).
 *
 * <p>신청 트랜잭션이 커밋된 뒤에만 실행되고, 알림 저장이 실패해도 예외를 던지지 않는다. 메서드에 @Transactional(REQUIRES_NEW)를 두지 않고
 * TransactionTemplate을 쓰는 이유: 저장 중 예외로 트랜잭션이 rollback-only가 되면 어노테이션 방식은 커밋 시점에 예외가 밖으로 새어 나갈 수 있다.
 * 템플릿 호출 전체를 try/catch로 감싸면 모든 실패를 여기서 삼킨다.
 */
@Component
public class NotificationListener {

  private static final int MAX_TITLE_LENGTH = 150;

  private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);

  private final NotificationRepository notificationRepository;
  private final CourseSessionRepository courseSessionRepository;
  private final Clock clock;
  private final TransactionTemplate transactionTemplate;

  public NotificationListener(
      NotificationRepository notificationRepository,
      CourseSessionRepository courseSessionRepository,
      Clock clock,
      PlatformTransactionManager transactionManager) {
    this.notificationRepository = notificationRepository;
    this.courseSessionRepository = courseSessionRepository;
    this.clock = clock;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
    this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
  }

  @Async("notificationExecutor")
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void on(EnrollmentConfirmedEvent event) {
    try {
      transactionTemplate.executeWithoutResult(status -> save(event));
    } catch (RuntimeException e) {
      log.warn(
          "notification failed: enrollmentId={}, reason={}, error={}",
          event.enrollmentId(),
          event.reason(),
          e.getClass().getSimpleName());
    }
  }

  private void save(EnrollmentConfirmedEvent event) {
    CourseSession session = courseSessionRepository.findById(event.sessionId()).orElse(null);
    if (session == null) {
      log.warn(
          "notification failed: enrollmentId={}, reason={}, error={}",
          event.enrollmentId(),
          event.reason(),
          "SessionNotFound");
      return;
    }
    NotificationType type = NotificationType.from(event.reason());
    notificationRepository.saveAndFlush(
        Notification.of(
            event.employeeId(),
            event.enrollmentId(),
            type,
            message(type, session),
            clock.instant()));
    log.info(
        "notification saved: type={}, enrollmentId={}, sessionId={}, employeeId={}",
        type,
        event.enrollmentId(),
        event.sessionId(),
        event.employeeId());
  }

  private static String message(NotificationType type, CourseSession session) {
    String title = abbreviate(session.getCourse().getTitle());
    return switch (type) {
      case ENROLLMENT_CONFIRMED ->
          "'%s' %s 회차 수강 신청이 확정되었습니다.".formatted(title, session.getStartDate());
      case WAITLIST_PROMOTED ->
          "'%s' %s 회차 대기에서 확정으로 바뀌었습니다.".formatted(title, session.getStartDate());
    };
  }

  /** message 컬럼이 200자이므로 과정명은 150자(코드포인트 기준, 서로게이트 쌍을 자르지 않는다)까지만 쓰고, 잘렸으면 "…"를 붙인다. */
  private static String abbreviate(String title) {
    if (title.codePointCount(0, title.length()) <= MAX_TITLE_LENGTH) {
      return title;
    }
    int end = title.offsetByCodePoints(0, MAX_TITLE_LENGTH);
    return title.substring(0, end) + "…";
  }
}
