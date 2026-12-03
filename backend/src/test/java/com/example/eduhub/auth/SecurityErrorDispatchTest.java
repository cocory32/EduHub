package com.example.eduhub.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/** 실제 서블릿 컨테이너로 /error 포워딩까지 확인한다. 데이터를 쓰지 않는 호출만 한다. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class SecurityErrorDispatchTest {

  @Autowired private TestRestTemplate rest;

  @Test
  @DisplayName("깨진 JSON으로 로그인하면 401이 아니라 400")
  void login_brokenJson_returns400() {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);

    ResponseEntity<String> response =
        rest.postForEntity(
            "/api/v1/auth/login", new HttpEntity<>("{broken", headers), String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
  }

  @Test
  @DisplayName("토큰 없이 잘못된 형식의 id로 과정을 조회하면 400")
  void getCourse_typeMismatch_returns400() {
    ResponseEntity<String> response = rest.getForEntity("/api/v1/courses/abc", String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
  }

  @Test
  @DisplayName("토큰 없이 없는 경로를 조회하면 404")
  void getUnknownPath_returns404() {
    ResponseEntity<String> response = rest.getForEntity("/api/v1/courses/1/nope", String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }
}
