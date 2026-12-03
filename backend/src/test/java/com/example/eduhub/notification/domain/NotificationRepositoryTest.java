package com.example.eduhub.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.domain.CourseRepository;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.employee.domain.Employee;
import com.example.eduhub.employee.domain.EmployeeRepository;
import com.example.eduhub.enrollment.domain.Enrollment;
import com.example.eduhub.enrollment.domain.EnrollmentConfirmedEvent.Reason;
import com.example.eduhub.enrollment.domain.EnrollmentRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

/** 실제 PostgreSQL(.env의 TEST_DB_*)에서 V6 스키마와 유니크 인덱스를 확인한다. 각 테스트는 끝나면 롤백된다. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class NotificationRepositoryTest {

  @Autowired private NotificationRepository notificationRepository;
  @Autowired private EnrollmentRepository enrollmentRepository;
  @Autowired private EmployeeRepository employeeRepository;
  @Autowired private CourseRepository courseRepository;

  private Long employeeId;
  private Long enrollmentId;

  @BeforeEach
  void setUp() {
    Course course = new Course("Spring Boot 입문", "BACKEND", null);
    CourseSession session = course.addSession(LocalDate.of(2026, 12, 1), "본사 3층", 2);
    courseRepository.saveAndFlush(course);
    employeeId =
        employeeRepository
            .saveAndFlush(new Employee("N1001", "알림테스트", null, "hash", Employee.Role.EMPLOYEE))
            .getId();
    enrollmentId =
        enrollmentRepository
            .saveAndFlush(Enrollment.confirmed(session, employeeId, Instant.now()))
            .getId();
  }

  @Test
  @DisplayName("FR-09: 알림을 저장하고 신청 ID로 조회할 수 있다")
  void saveAndFind() {
    notificationRepository.saveAndFlush(
        Notification.of(
            employeeId, enrollmentId, NotificationType.ENROLLMENT_CONFIRMED, "확정", Instant.now()));

    List<Notification> found = notificationRepository.findByEnrollmentId(enrollmentId);

    assertThat(found).hasSize(1);
    assertThat(found.get(0).getId()).isNotNull();
    assertThat(found.get(0).getEmployeeId()).isEqualTo(employeeId);
    assertThat(found.get(0).getType()).isEqualTo(NotificationType.ENROLLMENT_CONFIRMED);
    assertThat(found.get(0).getMessage()).isEqualTo("확정");
  }

  @Test
  @DisplayName("FR-09: 같은 (신청, 종류) 알림을 두 번 저장하면 유니크 인덱스가 막는다")
  void duplicate_rejectedByIndex() {
    notificationRepository.saveAndFlush(
        Notification.of(
            employeeId, enrollmentId, NotificationType.ENROLLMENT_CONFIRMED, "확정", Instant.now()));

    assertThatThrownBy(
            () ->
                notificationRepository.saveAndFlush(
                    Notification.of(
                        employeeId,
                        enrollmentId,
                        NotificationType.ENROLLMENT_CONFIRMED,
                        "확정 again",
                        Instant.now())))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  @DisplayName("같은 신청이라도 종류가 다르면 저장할 수 있다")
  void differentType_allowed() {
    notificationRepository.saveAndFlush(
        Notification.of(
            employeeId, enrollmentId, NotificationType.ENROLLMENT_CONFIRMED, "확정", Instant.now()));
    notificationRepository.saveAndFlush(
        Notification.of(
            employeeId, enrollmentId, NotificationType.WAITLIST_PROMOTED, "승급", Instant.now()));

    assertThat(notificationRepository.findByEnrollmentId(enrollmentId)).hasSize(2);
  }

  @Test
  @DisplayName("이벤트 사유를 알림 종류로 바꾼다")
  void typeFromReason() {
    assertThat(NotificationType.from(Reason.APPLIED))
        .isEqualTo(NotificationType.ENROLLMENT_CONFIRMED);
    assertThat(NotificationType.from(Reason.PROMOTED))
        .isEqualTo(NotificationType.WAITLIST_PROMOTED);
  }
}
