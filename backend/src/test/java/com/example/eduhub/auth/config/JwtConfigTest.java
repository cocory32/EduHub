package com.example.eduhub.auth.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;

class JwtConfigTest {

  // 테스트 전용 값이다. 실제 비밀키가 아니다.
  private static final String SECRET_A = "test-only-secret-a-0123456789-abcdefghij";
  private static final String SECRET_B = "test-only-secret-b-0123456789-abcdefghij";

  private String token(JwtEncoder encoder) {
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .subject("7")
            .claim("role", "ADMIN")
            .issuer("eduhub")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(60))
            .build();
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
    return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }

  private String tokenWith(JwtEncoder encoder, String issuer, Instant expiresAt) {
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .subject("7")
            .claim("role", "ADMIN")
            .issuer(issuer)
            .issuedAt(expiresAt.minusSeconds(60))
            .expiresAt(expiresAt)
            .build();
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
    return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
  }

  @Test
  void 만료된_토큰은_거부한다() {
    JwtConfig config = new JwtConfig(SECRET_A);
    String expired = tokenWith(config.jwtEncoder(), "eduhub", Instant.now().minusSeconds(120));

    assertThatThrownBy(() -> config.jwtDecoder().decode(expired)).isInstanceOf(JwtException.class);
  }

  @Test
  void 발급자가_다른_토큰은_거부한다() {
    JwtConfig config = new JwtConfig(SECRET_A);
    String other = tokenWith(config.jwtEncoder(), "other", Instant.now().plusSeconds(60));

    assertThatThrownBy(() -> config.jwtDecoder().decode(other)).isInstanceOf(JwtException.class);
  }

  @Test
  void 발급자가_eduhub인_토큰은_통과한다() {
    JwtConfig config = new JwtConfig(SECRET_A);
    String ok = tokenWith(config.jwtEncoder(), "eduhub", Instant.now().plusSeconds(60));

    assertThat(config.jwtDecoder().decode(ok).getSubject()).isEqualTo("7");
  }

  @Test
  void 비밀키가_32바이트_미만이면_생성자에서_예외() {
    String secret31 = "a".repeat(31);

    assertThatThrownBy(() -> new JwtConfig(secret31))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("EDUHUB_JWT_SECRET");
  }

  @Test
  void 인코더가_만든_토큰을_디코더가_읽는다() {
    JwtConfig config = new JwtConfig(SECRET_A);

    Jwt jwt = config.jwtDecoder().decode(token(config.jwtEncoder()));

    assertThat(jwt.getSubject()).isEqualTo("7");
    assertThat(jwt.getClaimAsString("role")).isEqualTo("ADMIN");
  }

  @Test
  void 다른_비밀키로_서명한_토큰은_거부한다() {
    String forged = token(new JwtConfig(SECRET_B).jwtEncoder());
    JwtDecoder decoder = new JwtConfig(SECRET_A).jwtDecoder();

    assertThatThrownBy(() -> decoder.decode(forged)).isInstanceOf(JwtException.class);
  }
}
