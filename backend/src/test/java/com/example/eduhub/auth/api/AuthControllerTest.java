package com.example.eduhub.auth.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.eduhub.employee.domain.Employee;
import com.example.eduhub.employee.domain.Employee.Role;
import com.example.eduhub.employee.domain.EmployeeRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthControllerTest {

  private static final String PASSWORD = "pw-test-1234";
  private static final String COURSE_JSON = "{\"title\":\"새 과정\",\"category\":\"BACKEND\"}";

  @Autowired private MockMvc mockMvc;
  @Autowired private EmployeeRepository employeeRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private JwtEncoder jwtEncoder;

  @BeforeEach
  void setUp() {
    String hash = passwordEncoder.encode(PASSWORD);
    employeeRepository.save(new Employee("T9001", "테스트사원", "개발팀", hash, Role.EMPLOYEE));
    employeeRepository.save(new Employee("T9002", "테스트관리", "운영팀", hash, Role.ADMIN));
  }

  private String loginBody(String employeeNo, String password) {
    return "{\"employeeNo\":\"" + employeeNo + "\",\"password\":\"" + password + "\"}";
  }

  private String login(String employeeNo) throws Exception {
    String body =
        mockMvc
            .perform(
                post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(loginBody(employeeNo, PASSWORD)))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return objectMapper.readTree(body).get("accessToken").asText();
  }

  @Test
  @DisplayName("로그인하면 200과 토큰, 그 토큰으로 /me가 200")
  void login_then_me() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody("T9001", PASSWORD)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty())
        .andExpect(jsonPath("$.expiresIn").isNumber())
        .andExpect(jsonPath("$.user.role").value("EMPLOYEE"))
        .andExpect(jsonPath("$.user.name").value("테스트사원"));

    String token = login("T9001");
    mockMvc
        .perform(get("/api/v1/me").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("테스트사원"))
        .andExpect(jsonPath("$.role").value("EMPLOYEE"))
        .andExpect(jsonPath("$.employeeId").isNumber());
  }

  @Test
  @DisplayName("비밀번호가 틀리거나 없는 사번이면 401, 메시지는 같다")
  void login_invalid_sameMessage() throws Exception {
    String wrongPassword =
        mockMvc
            .perform(
                post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(loginBody("T9001", "wrong")))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String unknown =
        mockMvc
            .perform(
                post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(loginBody("NOPE", PASSWORD)))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertEquals(
        objectMapper.readTree(wrongPassword).get("message"),
        objectMapper.readTree(unknown).get("message"));
  }

  @Test
  @DisplayName("사번이 비어 있으면 400과 VALIDATION_FAILED")
  void login_blankEmployeeNo_returns400() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody("", PASSWORD)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
  }

  @Test
  @DisplayName("토큰 없이 /me를 호출하면 401과 UNAUTHENTICATED")
  void me_noToken_returns401() throws Exception {
    mockMvc
        .perform(get("/api/v1/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  @DisplayName("만료된 토큰으로 /me를 호출하면 401과 UNAUTHENTICATED")
  void me_expiredToken_returns401() throws Exception {
    Instant exp = Instant.now().minusSeconds(300);
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .subject("1")
            .claim("role", "EMPLOYEE")
            .issuer("eduhub")
            .issuedAt(exp.minusSeconds(60))
            .expiresAt(exp)
            .build();
    String expired =
        jwtEncoder
            .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .getTokenValue();

    mockMvc
        .perform(get("/api/v1/me").header("Authorization", "Bearer " + expired))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  @DisplayName("위조 토큰으로 /me를 호출하면 401과 UNAUTHENTICATED")
  void me_forgedToken_returns401() throws Exception {
    mockMvc
        .perform(get("/api/v1/me").header("Authorization", "Bearer abc.def.ghi"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  @DisplayName("실제 ADMIN 토큰으로 과정을 등록하면 201")
  void createCourse_adminToken_returns201() throws Exception {
    String token = login("T9002");
    mockMvc
        .perform(
            post("/api/v1/courses")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(COURSE_JSON))
        .andExpect(status().isCreated());
  }

  @Test
  @DisplayName("실제 EMPLOYEE 토큰으로 과정을 등록하면 403")
  void createCourse_employeeToken_returns403() throws Exception {
    String token = login("T9001");
    mockMvc
        .perform(
            post("/api/v1/courses")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(COURSE_JSON))
        .andExpect(status().isForbidden());
  }
}
