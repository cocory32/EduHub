package com.example.eduhub.enrollment;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.eduhub.TestAuth;
import com.example.eduhub.course.domain.Course;
import com.example.eduhub.course.domain.CourseRepository;
import com.example.eduhub.course.domain.CourseSession;
import com.example.eduhub.employee.domain.Employee;
import com.example.eduhub.employee.domain.EmployeeRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EnrollmentSecurityTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private CourseRepository courseRepository;
  @Autowired private EmployeeRepository employeeRepository;

  private Employee e1;
  private Employee e2;
  private Employee e3;
  private Long sessionId;
  private Long singleSeatSessionId;

  @BeforeEach
  void setUp() {
    e1 = employeeRepository.save(new Employee("T9001", "테스트1", "팀", null, Employee.Role.EMPLOYEE));
    e2 = employeeRepository.save(new Employee("T9002", "테스트2", "팀", null, Employee.Role.EMPLOYEE));
    e3 = employeeRepository.save(new Employee("T9003", "테스트3", "팀", null, Employee.Role.EMPLOYEE));
    Course course = new Course("보안 테스트 과정", "TEST", "설명");
    CourseSession open = course.addSession(LocalDate.now().plusDays(30), "A실", 10);
    CourseSession single = course.addSession(LocalDate.now().plusDays(31), "B실", 2);
    courseRepository.saveAndFlush(course);
    sessionId = open.getId();
    singleSeatSessionId = single.getId();
  }

  private long enroll(Long targetSessionId, Employee who) throws Exception {
    MvcResult r =
        mockMvc
            .perform(
                post("/api/v1/sessions/" + targetSessionId + "/enrollments")
                    .with(TestAuth.as(who.getId(), "EMPLOYEE")))
            .andExpect(status().isCreated())
            .andReturn();
    Number id = JsonPath.read(r.getResponse().getContentAsString(), "$.id");
    return id.longValue();
  }

  @Test
  @DisplayName("토큰 없이 신청하면 401")
  void enroll_withoutToken_401() throws Exception {
    mockMvc
        .perform(post("/api/v1/sessions/" + sessionId + "/enrollments"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("X-Employee-Id 헤더가 있어도 신청자는 토큰의 sub다")
  void enroll_ignoresHeader() throws Exception {
    long id =
        JsonPath.<Number>read(
                mockMvc
                    .perform(
                        post("/api/v1/sessions/" + sessionId + "/enrollments")
                            .header("X-Employee-Id", "999")
                            .with(TestAuth.as(e1.getId(), "EMPLOYEE")))
                    .andExpect(status().isCreated())
                    .andReturn()
                    .getResponse()
                    .getContentAsString(),
                "$.id")
            .longValue();

    // 헤더의 999가 아니라 토큰의 e1이 신청자이므로 e1은 본인 신청을 조회할 수 있다.
    mockMvc
        .perform(get("/api/v1/enrollments/" + id).with(TestAuth.as(e1.getId(), "EMPLOYEE")))
        .andExpect(status().isOk());
    // 같은 토큰으로 다시 신청하면 중복이다.
    mockMvc
        .perform(
            post("/api/v1/sessions/" + sessionId + "/enrollments")
                .header("X-Employee-Id", "999")
                .with(TestAuth.as(e1.getId(), "EMPLOYEE")))
        .andExpect(status().isConflict());
  }

  @Test
  @DisplayName("다른 사람의 신청 조회와 취소는 404, 본인 취소는 200")
  void othersGetAndCancel_404_ownCancel_200() throws Exception {
    long id = enroll(sessionId, e1);

    mockMvc
        .perform(get("/api/v1/enrollments/" + id).with(TestAuth.as(e2.getId(), "EMPLOYEE")))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            post("/api/v1/enrollments/" + id + "/cancel").with(TestAuth.as(e2.getId(), "EMPLOYEE")))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            post("/api/v1/enrollments/" + id + "/cancel").with(TestAuth.as(e1.getId(), "EMPLOYEE")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CANCELED"));
  }

  @Test
  @DisplayName("정원 2(대기 한도 1): 세 번째는 대기 1번이고 확정자가 취소하면 확정으로 승급한다")
  void waitingPromotedAfterCancel() throws Exception {
    long first = enroll(singleSeatSessionId, e1);
    enroll(singleSeatSessionId, e2);
    long second = enroll(singleSeatSessionId, e3);

    mockMvc
        .perform(get("/api/v1/enrollments/" + second).with(TestAuth.as(e3.getId(), "EMPLOYEE")))
        .andExpect(jsonPath("$.status").value("WAITING"))
        .andExpect(jsonPath("$.waitingNumber").value(1));

    mockMvc
        .perform(
            post("/api/v1/enrollments/" + first + "/cancel")
                .with(TestAuth.as(e1.getId(), "EMPLOYEE")))
        .andExpect(status().isOk());

    mockMvc
        .perform(get("/api/v1/enrollments/" + second).with(TestAuth.as(e3.getId(), "EMPLOYEE")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CONFIRMED"));
  }
}
