package com.example.eduhub.course.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.eduhub.TestAuth;
import com.example.eduhub.auth.config.JwtConfig;
import com.example.eduhub.auth.config.RestAuthErrorHandlers;
import com.example.eduhub.auth.config.SecurityConfig;
import com.example.eduhub.course.api.dto.CourseRequest;
import com.example.eduhub.course.application.CourseCommandService;
import com.example.eduhub.course.domain.CourseClosedException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CourseAdminController.class)
@Import({SecurityConfig.class, RestAuthErrorHandlers.class, JwtConfig.class})
@ActiveProfiles("test")
class CourseAdminControllerTest {

  private static final String COURSE_JSON = "{\"title\":\"새 과정\",\"category\":\"BACKEND\"}";
  private static final String SESSION_JSON =
      "{\"startDate\":\"2026-12-01\",\"place\":\"본사 3층\",\"capacity\":10}";

  @Autowired private MockMvc mockMvc;

  @MockitoBean private CourseCommandService courseCommandService;

  @Test
  @DisplayName("제목 없이 등록하면 400과 VALIDATION_FAILED")
  void createCourse_blankTitle_returns400() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/courses")
                .with(TestAuth.as(1L, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"\",\"category\":\"BACKEND\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
  }

  @Test
  @DisplayName("종료된 과정을 수정하면 409와 COURSE_CLOSED")
  void updateCourse_closed_returns409() throws Exception {
    given(courseCommandService.update(eq(1L), any(CourseRequest.class)))
        .willThrow(new CourseClosedException(1L));

    mockMvc
        .perform(
            put("/api/v1/courses/1")
                .with(TestAuth.as(1L, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"새 제목\",\"category\":\"BACKEND\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("COURSE_CLOSED"));
  }

  @Test
  @DisplayName("정원 0으로 회차를 추가하면 400")
  void addSession_zeroCapacity_returns400() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/courses/1/sessions")
                .with(TestAuth.as(1L, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"startDate\":\"2026-12-01\",\"place\":\"본사 3층\",\"capacity\":0}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("토큰 없이 과정을 등록하면 401과 UNAUTHENTICATED")
  void createCourse_noToken_returns401() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/courses").contentType(MediaType.APPLICATION_JSON).content(COURSE_JSON))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  @DisplayName("EMPLOYEE가 과정을 등록하면 403과 FORBIDDEN")
  void createCourse_employee_returns403() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/courses")
                .with(TestAuth.as(2L, "EMPLOYEE"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(COURSE_JSON))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  @DisplayName("ADMIN이 과정을 등록하면 201")
  void createCourse_admin_returns201() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/courses")
                .with(TestAuth.as(1L, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(COURSE_JSON))
        .andExpect(status().isCreated());
  }

  @Test
  @DisplayName("EMPLOYEE가 회차를 추가하면 403")
  void addSession_employee_returns403() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/courses/1/sessions")
                .with(TestAuth.as(2L, "EMPLOYEE"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(SESSION_JSON))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("EMPLOYEE가 과정을 종료하면 403")
  void closeCourse_employee_returns403() throws Exception {
    mockMvc
        .perform(post("/api/v1/courses/1/close").with(TestAuth.as(2L, "EMPLOYEE")))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("EMPLOYEE가 과정을 수정하면 403")
  void updateCourse_employee_returns403() throws Exception {
    mockMvc
        .perform(
            put("/api/v1/courses/1")
                .with(TestAuth.as(2L, "EMPLOYEE"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(COURSE_JSON))
        .andExpect(status().isForbidden());
  }
}
