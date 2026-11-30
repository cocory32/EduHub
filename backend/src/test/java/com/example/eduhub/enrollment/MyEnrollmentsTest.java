package com.example.eduhub.enrollment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.eduhub.TestAuth;
import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.domain.CourseRepository;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.employee.domain.Employee;
import com.example.eduhub.employee.domain.EmployeeRepository;
import com.example.eduhub.enrollment.api.dto.EnrollmentResponse;
import com.example.eduhub.enrollment.application.EnrollmentService;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** FR-07 내 신청 내역 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MyEnrollmentsTest {

  private static final String URL = "/api/v1/me/enrollments";

  @Autowired private MockMvc mockMvc;
  @Autowired private EmployeeRepository employeeRepository;
  @Autowired private CourseRepository courseRepository;
  @Autowired private EnrollmentService enrollmentService;
  @Autowired private EntityManager em;

  private Long kim;
  private Long lee;
  private Long park;
  private Long stranger;
  private EnrollmentResponse kimEnrollment;
  private EnrollmentResponse leeEnrollment;
  private EnrollmentResponse parkWaiting;

  @BeforeEach
  void setUp() {
    kim = saveEmployee("T7001");
    lee = saveEmployee("T7002");
    park = saveEmployee("T7003");
    stranger = saveEmployee("T7009");

    // 다른 회차를 먼저 만들어 대기자의 id가 이쪽 신청들보다 작게 한다 (w.session = s 조건 검증용)
    Course other = new Course("다른 과정", "BACKEND", null);
    CourseSession otherSession = other.addSession(LocalDate.now().plusDays(5), "별관", 2);
    Course spring = new Course("Spring Boot 입문", "BACKEND", null);
    // 정원 4, 대기 한도는 정원의 50%라 2명
    CourseSession full = spring.addSession(LocalDate.now().plusDays(7), "본관", 4);
    Course jpa = new Course("JPA 실전", "BACKEND", null);
    CourseSession open = jpa.addSession(LocalDate.now().plusDays(14), "온라인", 10);
    Course extra = new Course("취소될 과정", "BACKEND", null);
    CourseSession extraSession = extra.addSession(LocalDate.now().plusDays(20), "지하", 10);
    courseRepository.saveAndFlush(other);
    courseRepository.saveAndFlush(spring);
    courseRepository.saveAndFlush(jpa);
    courseRepository.saveAndFlush(extra);

    enrollmentService.enroll(otherSession.getId(), saveEmployee("T7007")); // 확정
    enrollmentService.enroll(otherSession.getId(), saveEmployee("T7008")); // 확정
    enrollmentService.enroll(otherSession.getId(), saveEmployee("T7010")); // 대기 1번 (다른 회차)

    kimEnrollment = enrollmentService.enroll(full.getId(), kim); // 확정
    enrollmentService.enroll(full.getId(), saveEmployee("T7004")); // 확정
    enrollmentService.enroll(full.getId(), saveEmployee("T7005")); // 확정
    enrollmentService.enroll(full.getId(), saveEmployee("T7006")); // 확정
    leeEnrollment = enrollmentService.enroll(full.getId(), lee); // 대기 1번
    parkWaiting = enrollmentService.enroll(full.getId(), park); // 대기 2번
    enrollmentService.enroll(open.getId(), park); // 확정
    EnrollmentResponse canceled = enrollmentService.enroll(extraSession.getId(), park);
    enrollmentService.cancel(canceled.id(), park); // 취소
  }

  private Long saveEmployee(String no) {
    return employeeRepository
        .save(new Employee(no, "사원" + no, "팀", null, Employee.Role.EMPLOYEE))
        .getId();
  }

  @Test
  @DisplayName("내 신청만 최근 신청순으로 과정 정보와 함께 보여 주고, 대기일 때만 순번이 있다")
  void myEnrollments_onlyMine_latestFirst_withWaitingNumber() throws Exception {
    mockMvc
        .perform(get(URL).with(TestAuth.as(park, "EMPLOYEE")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(3))
        .andExpect(jsonPath("$[0].courseTitle").value("취소될 과정"))
        .andExpect(jsonPath("$[0].status").value("CANCELED"))
        .andExpect(jsonPath("$[0].waitingNumber").doesNotExist())
        .andExpect(jsonPath("$[1].courseTitle").value("JPA 실전"))
        .andExpect(jsonPath("$[1].place").value("온라인"))
        .andExpect(jsonPath("$[1].status").value("CONFIRMED"))
        .andExpect(jsonPath("$[1].waitingNumber").doesNotExist())
        .andExpect(jsonPath("$[2].courseTitle").value("Spring Boot 입문"))
        .andExpect(jsonPath("$[2].status").value("WAITING"))
        .andExpect(jsonPath("$[2].waitingNumber").value(2));
    mockMvc
        .perform(get(URL).with(TestAuth.as(lee, "EMPLOYEE")))
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].status").value("WAITING"))
        .andExpect(jsonPath("$[0].waitingNumber").value(1));
    mockMvc
        .perform(get(URL).with(TestAuth.as(kim, "EMPLOYEE")))
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].status").value("CONFIRMED"))
        .andExpect(jsonPath("$[0].waitingNumber").doesNotExist());
  }

  @Test
  @DisplayName("신청 응답의 대기 순번과 내 신청 내역의 순번이 같다")
  void waitingNumber_matchesEnrollResponse() throws Exception {
    assertThat(leeEnrollment.waitingNumber()).isEqualTo(1);
    assertThat(parkWaiting.waitingNumber()).isEqualTo(2);

    mockMvc
        .perform(get(URL).param("status", "WAITING").with(TestAuth.as(lee, "EMPLOYEE")))
        .andExpect(jsonPath("$[0].waitingNumber").value(leeEnrollment.waitingNumber()));
    mockMvc
        .perform(get(URL).param("status", "WAITING").with(TestAuth.as(park, "EMPLOYEE")))
        .andExpect(jsonPath("$[0].waitingNumber").value(parkWaiting.waitingNumber()));
  }

  @Test
  @DisplayName("확정자가 취소하면 대기 순번이 줄고 1순위는 확정으로 승급한다")
  void waitingNumber_decreasesAfterCancel() throws Exception {
    enrollmentService.cancel(kimEnrollment.id(), kim);

    mockMvc
        .perform(get(URL).with(TestAuth.as(lee, "EMPLOYEE")))
        .andExpect(jsonPath("$[0].status").value("CONFIRMED"))
        .andExpect(jsonPath("$[0].waitingNumber").doesNotExist());
    mockMvc
        .perform(get(URL).param("status", "WAITING").with(TestAuth.as(park, "EMPLOYEE")))
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].waitingNumber").value(1));
    mockMvc
        .perform(get(URL).with(TestAuth.as(kim, "EMPLOYEE")))
        .andExpect(jsonPath("$[0].status").value("CANCELED"))
        .andExpect(jsonPath("$[0].waitingNumber").doesNotExist());
  }

  @Test
  @DisplayName("status로 거를 수 있다")
  void myEnrollments_statusFilter() throws Exception {
    mockMvc
        .perform(get(URL).param("status", "WAITING").with(TestAuth.as(park, "EMPLOYEE")))
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].status").value("WAITING"));
    mockMvc
        .perform(get(URL).param("status", "CANCELED").with(TestAuth.as(park, "EMPLOYEE")))
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].status").value("CANCELED"))
        .andExpect(jsonPath("$[0].waitingNumber").doesNotExist());
  }

  @Test
  @DisplayName("신청이 없는 사원은 200과 빈 배열")
  void myEnrollments_none_emptyArray() throws Exception {
    mockMvc
        .perform(get(URL).with(TestAuth.as(stranger, "EMPLOYEE")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(0));
  }

  @Test
  @DisplayName("status가 잘못되면 400")
  void myEnrollments_invalidStatus_400() throws Exception {
    mockMvc
        .perform(get(URL).param("status", "INVALID").with(TestAuth.as(park, "EMPLOYEE")))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("토큰이 없으면 401")
  void myEnrollments_withoutToken_401() throws Exception {
    mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("목록은 SQL 한 번으로 조회한다 (N+1 없음)")
  void myEnrollments_singleQuery() throws Exception {
    em.flush();
    em.clear();
    Statistics stats = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
    stats.clear();

    mockMvc.perform(get(URL).with(TestAuth.as(park, "EMPLOYEE"))).andExpect(status().isOk());

    assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
  }
}
