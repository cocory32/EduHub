package com.example.eduhub.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "eduhub.web-root=build/does-not-exist-web-root")
@ActiveProfiles("test")
class FrontendMissingRootTest {

  @Autowired TestRestTemplate rest;

  @Test
  void web_root_폴더가_없어도_기동하고_화면_경로는_404() {
    assertThat(rest.getForEntity("/index.html", String.class).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(rest.getForEntity("/courses", String.class).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }
}
