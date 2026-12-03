package com.example.eduhub.auth.application;

import com.example.eduhub.auth.CurrentUser;
import com.example.eduhub.employee.domain.Employee;
import com.example.eduhub.employee.domain.EmployeeRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AuthService {

  private static final String ISSUER = "eduhub";

  public record LoginResult(String token, long expiresIn, CurrentUser user) {}

  private final EmployeeRepository employeeRepository;
  private final PasswordEncoder passwordEncoder;
  private final JwtEncoder jwtEncoder;
  private final Clock clock;
  private final Duration ttl;

  public AuthService(
      EmployeeRepository employeeRepository,
      PasswordEncoder passwordEncoder,
      JwtEncoder jwtEncoder,
      Clock clock,
      @Value("${eduhub.jwt.ttl-minutes}") long ttlMinutes) {
    this.employeeRepository = employeeRepository;
    this.passwordEncoder = passwordEncoder;
    this.jwtEncoder = jwtEncoder;
    this.clock = clock;
    this.ttl = Duration.ofMinutes(ttlMinutes);
  }

  /**
   * 사번이 없거나 비밀번호가 없는 계정도 같은 시간이 걸리도록, 이 더미 해시로 비교를 한 번 돌린다. 응답 시간으로 사번 존재 여부를 알아내는 것(사용자 열거)을 막는다.
   */
  private String dummyHash() {
    if (dummyHash == null) {
      dummyHash = passwordEncoder.encode("eduhub-dummy-password-for-timing");
    }
    return dummyHash;
  }

  private volatile String dummyHash;

  public LoginResult login(String employeeNo, String password) {
    Employee found = employeeRepository.findByEmployeeNo(employeeNo).orElse(null);
    boolean hasPassword = found != null && found.hasPassword();
    String hash = hasPassword ? found.getPasswordHash() : dummyHash();
    boolean matches = passwordEncoder.matches(password, hash);
    if (!hasPassword || !matches) {
      throw new InvalidCredentialsException();
    }
    Employee employee = found;

    Instant now = clock.instant();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuer(ISSUER)
            .subject(String.valueOf(employee.getId()))
            .claim("name", employee.getName())
            .claim("role", employee.getRole().name())
            .issuedAt(now)
            .expiresAt(now.plus(ttl))
            .build();
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
    String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

    CurrentUser user = new CurrentUser(employee.getId(), employee.getName(), employee.getRole());
    return new LoginResult(token, ttl.toSeconds(), user);
  }
}
