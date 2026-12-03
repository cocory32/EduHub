package com.example.eduhub.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import com.example.eduhub.auth.CurrentUser;
import com.example.eduhub.auth.config.JwtConfig;
import com.example.eduhub.employee.domain.Employee;
import com.example.eduhub.employee.domain.Employee.Role;
import com.example.eduhub.employee.domain.EmployeeRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

  // 테스트 전용 값이다. 실제 비밀키가 아니다.
  private static final String SECRET = "test-only-secret-a-0123456789-abcdefghij";
  private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.SECONDS);

  @Mock private EmployeeRepository employeeRepository;

  private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
  private final JwtConfig jwtConfig = new JwtConfig(SECRET);
  private AuthService service;

  @BeforeEach
  void setUp() {
    service =
        new AuthService(
            employeeRepository,
            passwordEncoder,
            jwtConfig.jwtEncoder(),
            Clock.fixed(NOW, ZoneOffset.UTC),
            60);
  }

  private Employee employee(String hash, Role role) {
    Employee e = new Employee("E001", "홍길동", "개발", hash, role);
    ReflectionTestUtils.setField(e, "id", 7L);
    return e;
  }

  @Test
  void 올바른_비밀번호면_토큰과_expiresIn을_반환한다() {
    given(employeeRepository.findByEmployeeNo("E001"))
        .willReturn(Optional.of(employee(passwordEncoder.encode("pw1234"), Role.ADMIN)));

    AuthService.LoginResult result = service.login("E001", "pw1234");

    assertThat(result.expiresIn()).isEqualTo(3600);
    assertThat(result.user().employeeId()).isEqualTo(7L);
    assertThat(result.user().role()).isEqualTo(Role.ADMIN);
    Jwt jwt = jwtConfig.jwtDecoder().decode(result.token());
    assertThat(jwt.getSubject()).isEqualTo("7");
    assertThat(jwt.getClaimAsString("iss")).isEqualTo("eduhub");
    assertThat(jwt.getClaimAsString("name")).isEqualTo("홍길동");
    assertThat(jwt.getClaimAsString("role")).isEqualTo("ADMIN");
    assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
    assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plusSeconds(3600));
    assertThat(jwt.getHeaders().get("alg")).isEqualTo("HS256");
  }

  @Test
  void 없는_사번_틀린_비밀번호_해시없음은_같은_예외() {
    given(employeeRepository.findByEmployeeNo("NONE")).willReturn(Optional.empty());
    given(employeeRepository.findByEmployeeNo("E001"))
        .willReturn(Optional.of(employee(passwordEncoder.encode("pw1234"), Role.EMPLOYEE)));
    given(employeeRepository.findByEmployeeNo("E002"))
        .willReturn(Optional.of(employee(null, Role.EMPLOYEE)));

    InvalidCredentialsException unknown = thrown("NONE", "pw1234");
    InvalidCredentialsException wrong = thrown("E001", "bad");
    InvalidCredentialsException noHash = thrown("E002", "pw1234");

    assertThat(unknown.getCode()).isEqualTo("INVALID_CREDENTIALS");
    assertThat(unknown.getMessage()).isEqualTo("사번 또는 비밀번호가 올바르지 않습니다");
    assertThat(wrong.getMessage()).isEqualTo(unknown.getMessage());
    assertThat(noHash.getMessage()).isEqualTo(unknown.getMessage());
    assertThat(wrong.getStatus()).isEqualTo(unknown.getStatus());
    assertThat(noHash.getStatus().value()).isEqualTo(401);
  }

  @Test
  void 없는_사번이나_해시없는_계정도_비밀번호_비교를_한번_돌린다_사용자_열거_방지() {
    PasswordEncoder spyEncoder = org.mockito.Mockito.spy(new BCryptPasswordEncoder(4));
    AuthService timed =
        new AuthService(
            employeeRepository,
            spyEncoder,
            jwtConfig.jwtEncoder(),
            Clock.fixed(NOW, ZoneOffset.UTC),
            60);
    given(employeeRepository.findByEmployeeNo("NONE")).willReturn(Optional.empty());
    given(employeeRepository.findByEmployeeNo("E002"))
        .willReturn(Optional.of(employee(null, Role.EMPLOYEE)));

    assertThatThrownBy(() -> timed.login("NONE", "pw1234"))
        .isInstanceOf(InvalidCredentialsException.class);
    assertThatThrownBy(() -> timed.login("E002", "pw1234"))
        .isInstanceOf(InvalidCredentialsException.class);

    org.mockito.Mockito.verify(spyEncoder, org.mockito.Mockito.times(2))
        .matches(org.mockito.ArgumentMatchers.eq("pw1234"), org.mockito.ArgumentMatchers.any());
  }

  private InvalidCredentialsException thrown(String no, String pw) {
    return (InvalidCredentialsException)
        assertThatThrownBy(() -> service.login(no, pw))
            .isInstanceOf(InvalidCredentialsException.class)
            .actual();
  }

  @Test
  void CurrentUser_from은_sub_name_role을_꺼낸다() {
    Jwt jwt =
        Jwt.withTokenValue("t")
            .header("alg", "HS256")
            .subject("7")
            .claim("name", "홍길동")
            .claim("role", "ADMIN")
            .build();

    CurrentUser user = CurrentUser.from(jwt);

    assertThat(user).isEqualTo(new CurrentUser(7L, "홍길동", Role.ADMIN));
    assertThat(user.isAdmin()).isTrue();
    assertThat(new CurrentUser(1L, "a", Role.EMPLOYEE).isAdmin()).isFalse();
  }
}
