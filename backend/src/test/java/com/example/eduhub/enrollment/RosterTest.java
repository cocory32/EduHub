package com.example.eduhub.enrollment;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.eduhub.TestAuth;
import com.example.eduhub.common.config.ClockConfig;
import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.domain.CourseRepository;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.employee.domain.Employee;
import com.example.eduhub.employee.domain.EmployeeRepository;
import com.example.eduhub.enrollment.application.EnrollmentService;
import com.example.eduhub.enrollment.domain.EnrollmentRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** FR-08 회차 명단과 수료 처리 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RosterTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private EmployeeRepository employeeRepository;
  @Autowired private CourseRepository courseRepository;
  @Autowired private EnrollmentService enrollmentService;
  @Autowired private EnrollmentRepository enrollmentRepository;

  private Long admin;
  private Long kim; // 확정
  private Long lee; // 확정
  private Long park; // 대기 1
  private Long choi; // 대기 2
  private Long stranger; // 신청 없음
  private Long started; // 오늘 시작한 회차 (정원 4)
  private Long future; // 아직 시작하지 않은 회차 (started와 같은 신청 구성)
  private Long single; // 오늘 시작한 정원 1 회차 (신청 없음)

  @BeforeEach
  void setUp() {
    admin = saveEmployee("T8000", Employee.Role.ADMIN);
    kim = saveEmployee("T8001", Employee.Role.EMPLOYEE);
    lee = saveEmployee("T8002", Employee.Role.EMPLOYEE);
    park = saveEmployee("T8003", Employee.Role.EMPLOYEE);
    choi = saveEmployee("T8004", Employee.Role.EMPLOYEE);
    stranger = saveEmployee("T8009", Employee.Role.EMPLOYEE);

    Course course = new Course("Spring Boot 입문", "BACKEND", null);
    // 정원 4, 대기 한도는 정원의 50%라 2명
    LocalDate today = LocalDate.now(ClockConfig.BUSINESS_ZONE);
    CourseSession startedSession = course.addSession(today, "본관", 4);
    CourseSession futureSession = course.addSession(today.plusDays(7), "별관", 4);
    CourseSession singleSession = course.addSession(today, "소회의실", 1);
    courseRepository.saveAndFlush(course);
    started = startedSession.getId();
    future = futureSession.getId();
    single = singleSession.getId();

    Long filler1 = saveEmployee("T8005", Employee.Role.EMPLOYEE);
    Long filler2 = saveEmployee("T8006", Employee.Role.EMPLOYEE);
    for (Long session : List.of(started, future)) {
      enrollmentService.enroll(session, kim);
      enrollmentService.enroll(session, lee);
      enrollmentService.enroll(session, filler1);
      enrollmentService.enroll(session, filler2);
      enrollmentService.enroll(session, park); // 대기 1
      enrollmentService.enroll(session, choi); // 대기 2
    }
  }

  @Test
  @DisplayName("확정자가 취소하면 대기 1순위가 확정으로 올라가고 나머지 대기 순번이 당겨진다")
  void roster_afterCancel_promotesAndRenumbers() throws Exception {
    enrollmentService.cancel(enrollmentIdOf(future, kim), kim);

    mockMvc
        .perform(get(roster(future)).with(TestAuth.as(admin, "ADMIN")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.confirmed.length()").value(4))
        .andExpect(jsonPath("$.confirmed[?(@.employeeNo == 'T8001')]").isEmpty())
        .andExpect(jsonPath("$.confirmed[3].employeeNo").value("T8003"))
        .andExpect(jsonPath("$.confirmed[3].status").value("CONFIRMED"))
        .andExpect(jsonPath("$.waiting.length()").value(1))
        .andExpect(jsonPath("$.waiting[0].employeeNo").value("T8004"))
        .andExpect(jsonPath("$.waiting[0].waitingNumber").value(1));
  }

  @Test
  @DisplayName("사원 정보가 없는 신청도 명단에 남고 대기 순번이 FR-05와 같다")
  void roster_missingEmployeeRow_keptWithSameWaitingNumbers() throws Exception {
    // 정원 2(대기 한도 1) 회차에서 사원 행이 없는 ID(999999)를 대기 1번으로 둔다. inner join이면 명단에서 사라진다.
    Course course = new Course("고아 신청 확인", "BACKEND", null);
    CourseSession s = course.addSession(LocalDate.now(ClockConfig.BUSINESS_ZONE), "본관", 2);
    courseRepository.saveAndFlush(course);
    enrollmentService.enroll(s.getId(), kim);
    enrollmentService.enroll(s.getId(), lee);
    Long orphan = 999_999L;
    Integer orphanNumber = enrollmentService.enroll(s.getId(), orphan).waitingNumber();

    mockMvc
        .perform(get(roster(s.getId())).with(TestAuth.as(admin, "ADMIN")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.waiting.length()").value(1))
        .andExpect(jsonPath("$.waiting[0].employeeId").value(orphan))
        .andExpect(jsonPath("$.waiting[0].employeeNo").doesNotExist())
        .andExpect(jsonPath("$.waiting[0].waitingNumber").value(orphanNumber));
  }

  @Test
  @DisplayName("취소된 신청을 수료 요청하면 취소된 신청 사유")
  void complete_canceled_reason() throws Exception {
    cancelDirectly(started, kim);

    mockMvc
        .perform(
            post(completions(started))
                .with(TestAuth.as(admin, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(kim)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.length()").value(0))
        .andExpect(jsonPath("$.failed[0].reason").value("취소된 신청"));
  }

  @Test
  @DisplayName("취소 후 재신청한 확정 신청은 수료 처리된다")
  void complete_afterCancelAndReEnroll() throws Exception {
    cancelDirectly(started, kim);
    enrollmentService.enroll(started, kim); // 자리가 하나 비어 확정

    mockMvc
        .perform(
            post(completions(started))
                .with(TestAuth.as(admin, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(kim)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed[0]").value(kim))
        .andExpect(jsonPath("$.failed.length()").value(0));
  }

  @Test
  @DisplayName("D-09: 수료해도 정원이 풀리지 않아 새 신청은 확정되지 않는다")
  void completion_keepsSeat() throws Exception {
    enrollmentService.enroll(single, kim);
    mockMvc
        .perform(
            post(completions(single))
                .with(TestAuth.as(admin, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(kim)))
        .andExpect(jsonPath("$.completed[0]").value(kim));

    // 정원 1이면 대기 한도는 0이므로, 자리가 풀렸다면 확정이 되었을 신청이 대기 불가로 거절된다
    mockMvc
        .perform(post(enrollUrl(single)).with(TestAuth.as(lee, "EMPLOYEE")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("WAITLIST_FULL"));
  }

  @Test
  @DisplayName("D-09: 수료자는 같은 회차에 다시 신청할 수 없다")
  void completed_cannotReEnroll() throws Exception {
    enrollmentService.enroll(single, kim);
    mockMvc
        .perform(
            post(completions(single))
                .with(TestAuth.as(admin, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(kim)))
        .andExpect(jsonPath("$.completed[0]").value(kim));

    mockMvc
        .perform(post(enrollUrl(single)).with(TestAuth.as(kim, "EMPLOYEE")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("DUPLICATE_ENROLLMENT"));
  }

  @Test
  @DisplayName("수료 대상이 200명을 넘으면 400 VALIDATION_FAILED")
  void complete_tooManyIds_400() throws Exception {
    Long[] ids = new Long[201];
    for (int i = 0; i < ids.length; i++) {
      ids[i] = (long) i + 1;
    }

    mockMvc
        .perform(
            post(completions(started))
                .with(TestAuth.as(admin, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(ids)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
  }

  private Long enrollmentIdOf(Long sessionId, Long employeeId) {
    return enrollmentRepository
        .findBySessionIdAndEmployeeIdIn(sessionId, List.of(employeeId))
        .get(0)
        .getId();
  }

  /** 시작일 이후에는 서비스로 취소할 수 없으므로(D-01) 엔티티로 상태만 바꾼다. */
  private void cancelDirectly(Long sessionId, Long employeeId) {
    enrollmentRepository
        .findBySessionIdAndEmployeeIdIn(sessionId, List.of(employeeId))
        .get(0)
        .cancel(Instant.now());
    enrollmentRepository.flush();
  }

  private String enrollUrl(Long sessionId) {
    return "/api/v1/sessions/" + sessionId + "/enrollments";
  }

  @Test
  @DisplayName("명단은 확정자와 대기자를 사번·이름과 함께, 대기 순번 순으로 보여 준다")
  void roster_confirmedAndWaiting() throws Exception {
    mockMvc
        .perform(get(roster(started)).with(TestAuth.as(admin, "ADMIN")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.sessionId").value(started))
        .andExpect(jsonPath("$.courseTitle").value("Spring Boot 입문"))
        .andExpect(jsonPath("$.capacity").value(4))
        .andExpect(jsonPath("$.confirmed.length()").value(4))
        .andExpect(jsonPath("$.confirmed[0].employeeNo").value("T8001"))
        .andExpect(jsonPath("$.confirmed[0].name").value("사원T8001"))
        .andExpect(jsonPath("$.confirmed[0].status").value("CONFIRMED"))
        .andExpect(jsonPath("$.confirmed[0].waitingNumber").doesNotExist())
        .andExpect(jsonPath("$.waiting.length()").value(2))
        .andExpect(jsonPath("$.waiting[0].employeeNo").value("T8003"))
        .andExpect(jsonPath("$.waiting[0].waitingNumber").value(1))
        .andExpect(jsonPath("$.waiting[1].employeeNo").value("T8004"))
        .andExpect(jsonPath("$.waiting[1].waitingNumber").value(2));
  }

  @Test
  @DisplayName("사원 토큰은 403, 토큰이 없으면 401")
  void admin_only() throws Exception {
    mockMvc
        .perform(get(roster(started)).with(TestAuth.as(kim, "EMPLOYEE")))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post(completions(started))
                .with(TestAuth.as(kim, "EMPLOYEE"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(kim)))
        .andExpect(status().isForbidden());
    mockMvc.perform(get(roster(started))).andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("일부만 처리: 확정자는 수료, 대기·신청 없음은 사유. 다시 처리하면 이미 수료 처리됨")
  void complete_partial() throws Exception {
    mockMvc
        .perform(
            post(completions(started))
                .with(TestAuth.as(admin, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(kim, park, stranger, kim)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.length()").value(1))
        .andExpect(jsonPath("$.completed[0]").value(kim))
        .andExpect(jsonPath("$.failed.length()").value(2))
        .andExpect(jsonPath("$.failed[0].employeeId").value(park))
        .andExpect(jsonPath("$.failed[0].reason").value("대기 중인 신청"))
        .andExpect(jsonPath("$.failed[1].employeeId").value(stranger))
        .andExpect(jsonPath("$.failed[1].reason").value("이 회차 신청 내역 없음"));

    mockMvc
        .perform(
            post(completions(started))
                .with(TestAuth.as(admin, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(kim)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed.length()").value(0))
        .andExpect(jsonPath("$.failed[0].reason").value("이미 수료 처리됨"));

    mockMvc
        .perform(get(roster(started)).with(TestAuth.as(admin, "ADMIN")))
        .andExpect(jsonPath("$.confirmed[0].status").value("COMPLETED"))
        .andExpect(jsonPath("$.confirmed[1].status").value("CONFIRMED"));
  }

  @Test
  @DisplayName("시작일 전이면 409 COMPLETION_NOT_STARTED")
  void complete_beforeStart_409() throws Exception {
    mockMvc
        .perform(
            post(completions(future))
                .with(TestAuth.as(admin, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(kim)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("COMPLETION_NOT_STARTED"));
  }

  @Test
  @DisplayName("빈 목록은 400 VALIDATION_FAILED")
  void complete_emptyList_400() throws Exception {
    mockMvc
        .perform(
            post(completions(started))
                .with(TestAuth.as(admin, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
  }

  @Test
  @DisplayName("없는 회차는 404")
  void unknownSession_404() throws Exception {
    mockMvc
        .perform(get(roster(999_999L)).with(TestAuth.as(admin, "ADMIN")))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            post(completions(999_999L))
                .with(TestAuth.as(admin, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(kim)))
        .andExpect(status().isNotFound());
  }

  private Long saveEmployee(String no, Employee.Role role) {
    return employeeRepository.save(new Employee(no, "사원" + no, "팀", null, role)).getId();
  }

  private String roster(Long sessionId) {
    return "/api/v1/admin/sessions/" + sessionId + "/roster";
  }

  private String completions(Long sessionId) {
    return "/api/v1/admin/sessions/" + sessionId + "/completions";
  }

  private static String body(Long... ids) {
    StringBuilder sb = new StringBuilder("{\"employeeIds\":[");
    for (int i = 0; i < ids.length; i++) {
      sb.append(i == 0 ? "" : ",").append(ids[i]);
    }
    return sb.append("]}").toString();
  }
}
