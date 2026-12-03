package com.example.eduhub.enrollment.api;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.eduhub.TestAuth;
import com.example.eduhub.auth.config.JwtConfig;
import com.example.eduhub.auth.config.RestAuthErrorHandlers;
import com.example.eduhub.auth.config.SecurityConfig;
import com.example.eduhub.course.domain.SessionNotFoundException;
import com.example.eduhub.enrollment.api.dto.CompletionFailure;
import com.example.eduhub.enrollment.api.dto.CompletionResult;
import com.example.eduhub.enrollment.api.dto.RosterEntryResponse;
import com.example.eduhub.enrollment.api.dto.RosterResponse;
import com.example.eduhub.enrollment.application.RosterService;
import com.example.eduhub.enrollment.domain.CompletionNotStartedException;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AdminEnrollmentController.class)
@Import({SecurityConfig.class, RestAuthErrorHandlers.class, JwtConfig.class})
@ActiveProfiles("test")
class AdminEnrollmentControllerTest {

  private static final String ROSTER = "/api/v1/admin/sessions/10/roster";
  private static final String COMPLETIONS = "/api/v1/admin/sessions/10/completions";

  @Autowired private MockMvc mockMvc;

  @MockitoBean private RosterService rosterService;

  @Test
  @DisplayName("명단: 관리자는 200과 본문")
  void roster_admin_200() throws Exception {
    given(rosterService.roster(10L))
        .willReturn(
            new RosterResponse(
                10L,
                "과정",
                LocalDate.of(2026, 12, 15),
                4,
                List.of(new RosterEntryResponse(1L, 11L, "A1", "가", "CONFIRMED", null)),
                List.of(new RosterEntryResponse(2L, 12L, "A2", "나", "WAITING", 1))));

    mockMvc
        .perform(get(ROSTER).with(TestAuth.as(1L, "ADMIN")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.courseTitle").value("과정"))
        .andExpect(jsonPath("$.confirmed[0].employeeNo").value("A1"))
        .andExpect(jsonPath("$.waiting[0].waitingNumber").value(1));
  }

  @Test
  @DisplayName("명단: 사원은 403, 토큰 없음은 401, 없는 회차는 404")
  void roster_errors() throws Exception {
    mockMvc
        .perform(get(ROSTER).with(TestAuth.as(1L, "EMPLOYEE")))
        .andExpect(status().isForbidden());
    mockMvc.perform(get(ROSTER)).andExpect(status().isUnauthorized());

    given(rosterService.roster(10L)).willThrow(new SessionNotFoundException(10L));
    mockMvc
        .perform(get(ROSTER).with(TestAuth.as(1L, "ADMIN")))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("SESSION_NOT_FOUND"));
  }

  @Test
  @DisplayName("수료: 서비스 결과를 200으로 돌려준다")
  void complete_200() throws Exception {
    given(rosterService.complete(10L, List.of(1L, 2L)))
        .willReturn(
            new CompletionResult(List.of(1L), List.of(new CompletionFailure(2L, "대기 중인 신청"))));

    mockMvc
        .perform(
            post(COMPLETIONS)
                .with(TestAuth.as(9L, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"employeeIds\":[1,2]}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completed[0]").value(1))
        .andExpect(jsonPath("$.failed[0].employeeId").value(2))
        .andExpect(jsonPath("$.failed[0].reason").value("대기 중인 신청"));
  }

  @Test
  @DisplayName("수료: 빈 목록과 null 항목은 400 VALIDATION_FAILED")
  void complete_invalidBody_400() throws Exception {
    for (String json : List.of("{\"employeeIds\":[]}", "{\"employeeIds\":[null]}", "{}")) {
      mockMvc
          .perform(
              post(COMPLETIONS)
                  .with(TestAuth.as(9L, "ADMIN"))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(json))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
  }

  @Test
  @DisplayName("수료: 시작일 전이면 409, 사원은 403, 토큰 없음은 401")
  void complete_errors() throws Exception {
    given(rosterService.complete(10L, List.of(1L)))
        .willThrow(new CompletionNotStartedException(10L, LocalDate.of(2026, 12, 15)));

    mockMvc
        .perform(
            post(COMPLETIONS)
                .with(TestAuth.as(9L, "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"employeeIds\":[1]}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("COMPLETION_NOT_STARTED"));
    mockMvc
        .perform(
            post(COMPLETIONS)
                .with(TestAuth.as(1L, "EMPLOYEE"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"employeeIds\":[1]}"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post(COMPLETIONS)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"employeeIds\":[1]}"))
        .andExpect(status().isUnauthorized());
  }
}
