package com.example.eduhub.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.domain.CourseRepository;
import com.example.eduhub.enrollment.api.dto.EnrollmentResponse;
import com.example.eduhub.enrollment.application.EnrollmentService;
import com.example.eduhub.notification.domain.Notification;
import com.example.eduhub.notification.domain.NotificationRepository;
import com.example.eduhub.notification.domain.NotificationType;
import com.example.eduhub.support.AsyncTestSupport;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * FR-09: 실제 커밋 이후에만 알림이 남는지 확인한다. 롤백되면 AFTER_COMMIT 리스너가 돌지 않으므로 테스트 메서드에는 @Transactional을 쓰지 않고,
 * 끝나고 직접 지운다.
 */
@SpringBootTest
@ActiveProfiles("test")
class NotificationIntegrationTest {

  private static final String TITLE = "알림 통합 테스트 과정";

  @Autowired private EnrollmentService enrollmentService;
  @Autowired private CourseRepository courseRepository;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private PlatformTransactionManager transactionManager;
  @Autowired private ThreadPoolTaskExecutor notificationExecutor;
  @MockitoSpyBean private NotificationRepository notificationRepository;

  private Long courseId;
  private Long sessionId;
  private final List<Long> employeeIds = new ArrayList<>();

  @BeforeEach
  void setUp() {
    Course course = new Course(TITLE, "TEST", null);
    course.addSession(LocalDate.now().plusDays(30), "본사 3층", 2); // 정원 2, 대기 1
    courseId = courseRepository.save(course).getId();
    sessionId =
        jdbcTemplate.queryForObject(
            "select id from course_session where course_id = ?", Long.class, courseId);
  }

  @AfterEach
  void tearDown() {
    settle();
    jdbcTemplate.update(
        "delete from notification where enrollment_id in (select id from enrollment where session_id = ?)",
        sessionId);
    jdbcTemplate.update("delete from enrollment where session_id = ?", sessionId);
    jdbcTemplate.update("delete from course_session where course_id = ?", courseId);
    jdbcTemplate.update("delete from course where id = ?", courseId);
    for (Long id : employeeIds) {
      jdbcTemplate.update("delete from employee where id = ?", id);
    }
  }

  private Long newEmployee(String suffix) {
    String no = "N9" + suffix + (System.nanoTime() % 100000);
    Long id =
        jdbcTemplate.queryForObject(
            "insert into employee (employee_no, name, role) values (?, ?, 'EMPLOYEE') returning id",
            Long.class,
            no,
            "알림테스트" + suffix);
    employeeIds.add(id);
    return id;
  }

  /** 리스너는 비동기이므로 알림 실행기가 다 비워질 때까지 기다린다. */
  private void settle() {
    AsyncTestSupport.settle(notificationExecutor);
  }

  /** 저장이 끝난 뒤의 알림 목록. */
  private List<Notification> notificationsOf(Long enrollmentId) {
    settle();
    return notificationRepository.findByEnrollmentId(enrollmentId);
  }

  private List<Notification> awaitNotifications(Long enrollmentId) {
    await()
        .atMost(Duration.ofSeconds(5))
        .until(() -> !notificationRepository.findByEnrollmentId(enrollmentId).isEmpty());
    return notificationsOf(enrollmentId);
  }

  private long enrollmentCount() {
    return jdbcTemplate.queryForObject(
        "select count(*) from enrollment where session_id = ?", Long.class, sessionId);
  }

  private long notificationCount() {
    return jdbcTemplate.queryForObject(
        "select count(*) from notification where employee_id in (%s)"
            .formatted(
                employeeIds.stream().map(String::valueOf).reduce("0", (a, b) -> a + "," + b)),
        Long.class);
  }

  @Test
  @DisplayName("신청이 확정되면 ENROLLMENT_CONFIRMED 알림 1건이 저장된다")
  void confirmed_savesNotification() {
    Long employee = newEmployee("A");

    EnrollmentResponse response = enrollmentService.enroll(sessionId, employee);

    assertThat(response.status()).isEqualTo("CONFIRMED");
    List<Notification> found = awaitNotifications(response.id());
    assertThat(found).hasSize(1);
    Notification n = found.get(0);
    assertThat(n.getType()).isEqualTo(NotificationType.ENROLLMENT_CONFIRMED);
    assertThat(n.getEmployeeId()).isEqualTo(employee);
    assertThat(n.getEnrollmentId()).isEqualTo(response.id());
    assertThat(n.getMessage()).contains(TITLE);
  }

  @Test
  @DisplayName("확정자가 취소하면 승급한 대기자에게 WAITLIST_PROMOTED 1건, 대기 등록 시점에는 알림이 없다")
  void promoted_savesNotificationOnlyForPromoted() {
    Long a = newEmployee("A");
    Long b = newEmployee("B");
    Long c = newEmployee("C");
    EnrollmentResponse ra = enrollmentService.enroll(sessionId, a);
    enrollmentService.enroll(sessionId, b);

    EnrollmentResponse rc = enrollmentService.enroll(sessionId, c);

    assertThat(rc.status()).isEqualTo("WAITING");
    assertThat(notificationsOf(rc.id())).isEmpty();

    enrollmentService.cancel(ra.id(), a);

    List<Notification> found = awaitNotifications(rc.id());
    assertThat(found).hasSize(1);
    assertThat(found.get(0).getType()).isEqualTo(NotificationType.WAITLIST_PROMOTED);
    assertThat(found.get(0).getEmployeeId()).isEqualTo(c);
    assertThat(found.get(0).getMessage()).contains(TITLE);
  }

  @Test
  @DisplayName("트랜잭션이 실제로 롤백되면 신청도 알림도 없다")
  void rollback_noEnrollmentNoNotification() {
    Long employee = newEmployee("A");
    TransactionTemplate template = new TransactionTemplate(transactionManager);

    template.executeWithoutResult(
        status -> {
          enrollmentService.enroll(sessionId, employee);
          status.setRollbackOnly();
        });

    settle();
    verify(notificationRepository, never()).saveAndFlush(any());
    assertThat(enrollmentCount()).isZero();
    assertThat(notificationCount()).isZero();
  }

  @Test
  @DisplayName("과정명이 200자여도 문구를 줄여 알림 1건이 저장된다 (message ≤ 200자)")
  void longTitle_isTruncated() {
    Long employee = newEmployee("A");
    Course longCourse = new Course("가".repeat(200), "TEST", null);
    longCourse.addSession(LocalDate.now().plusDays(30), "본사 3층", 2);
    Long longCourseId = courseRepository.save(longCourse).getId();
    Long longSessionId =
        jdbcTemplate.queryForObject(
            "select id from course_session where course_id = ?", Long.class, longCourseId);
    try {
      EnrollmentResponse response = enrollmentService.enroll(longSessionId, employee);

      List<Notification> found = awaitNotifications(response.id());
      assertThat(found).hasSize(1);
      assertThat(found.get(0).getMessage()).hasSizeLessThanOrEqualTo(200).contains("…");
    } finally {
      settle();
      jdbcTemplate.update(
          "delete from notification where enrollment_id in (select id from enrollment where session_id = ?)",
          longSessionId);
      jdbcTemplate.update("delete from enrollment where session_id = ?", longSessionId);
      jdbcTemplate.update("delete from course_session where course_id = ?", longCourseId);
      jdbcTemplate.update("delete from course where id = ?", longCourseId);
    }
  }

  @Test
  @DisplayName("알림 저장이 실패해도 enroll은 정상 응답하고 신청은 커밋된다")
  void notificationFailure_doesNotAffectEnrollment() {
    Long employee = newEmployee("A");
    doThrow(new RuntimeException("boom")).when(notificationRepository).saveAndFlush(any());

    EnrollmentResponse response = enrollmentService.enroll(sessionId, employee);

    settle();
    verify(notificationRepository).saveAndFlush(any());
    assertThat(response.status()).isEqualTo("CONFIRMED");
    assertThat(enrollmentCount()).isEqualTo(1);
    assertThat(notificationCount()).isZero();
  }
}
