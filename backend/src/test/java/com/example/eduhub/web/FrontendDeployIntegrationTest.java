package com.example.eduhub.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FrontendDeployIntegrationTest {

  private static final String INDEX = "<html><body>shell-index</body></html>";
  private static final String SECRET = "top-secret-content";

  @TempDir static Path webRoot;

  @DynamicPropertySource
  static void props(DynamicPropertyRegistry registry) {
    registry.add("eduhub.web-root", () -> webRoot.toString());
  }

  @BeforeAll
  static void createFiles() throws IOException {
    write("shell/index.html", INDEX);
    write("shell/assets/app-abc.js", "console.log('app');");
    write("shell/hostInit.js", "console.log('init');");
    write("mfe/course/remoteEntry.js", "console.log('remote');");
    write("mfe/course/assets/page-def.js", "console.log('page');");
    write("mfe/course.prev/remoteEntry.js", "console.log('prev');");
    write("mfe/course.broken/assets/x.js", "console.log('broken');");
    Files.writeString(webRoot.resolveSibling("secret-" + webRoot.getFileName() + ".txt"), SECRET);
  }

  private static void write(String relative, String content) throws IOException {
    Path file = webRoot.resolve(relative);
    Files.createDirectories(file.getParent());
    Files.writeString(file, content);
  }

  // forward는 MockMvc가 실제로 처리하지 않으므로 내장 서버로 호출한다.
  @Autowired TestRestTemplate rest;
  @Autowired MockMvc mockMvc;

  @ParameterizedTest
  @ValueSource(
      strings = {"/", "/login", "/courses", "/courses/1", "/my/enrollments", "/admin/courses/new"})
  void spa경로는_index_html로_forward된다(String path) throws Exception {
    mockMvc.perform(get(path)).andExpect(forwardedUrl("/index.html"));
  }

  @Test
  void index_html은_no_cache로_직접_서비스된다() {
    ResponseEntity<String> res = rest.getForEntity("/index.html", String.class);
    assertThat(res.getBody()).isEqualTo(INDEX);
    assertThat(res.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).contains("no-cache");
  }

  @ParameterizedTest
  @ValueSource(strings = {"/", "/login", "/courses/1", "/admin/courses/new"})
  void spa경로는_index_html을_no_cache로_돌려준다(String path) {
    ResponseEntity<String> res = rest.getForEntity(path, String.class);
    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(res.getBody()).isEqualTo(INDEX);
    assertThat(res.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).contains("no-cache");
  }

  @ParameterizedTest
  @ValueSource(strings = {"/hostInit.js", "/mfe/course/remoteEntry.js"})
  void 진입_파일은_no_cache(String path) {
    ResponseEntity<String> res = rest.getForEntity(path, String.class);
    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(res.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).contains("no-cache");
  }

  @ParameterizedTest
  @ValueSource(strings = {"/assets/app-abc.js", "/mfe/course/assets/page-def.js"})
  void 해시_asset은_1년_immutable(String path) {
    ResponseEntity<String> res = rest.getForEntity(path, String.class);
    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(res.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL))
        .contains("max-age=31536000", "public", "immutable");
  }

  @Test
  void 토큰_없는_api는_401() {
    assertThat(rest.getForEntity("/api/v1/me/enrollments", String.class).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void 공개_api는_forward되지_않고_json() {
    ResponseEntity<String> res = rest.getForEntity("/api/v1/courses", String.class);
    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(res.getHeaders().getContentType().toString()).contains("json");
  }

  @Test
  void 없는_mfe_파일은_404() {
    assertThat(rest.getForEntity("/mfe/course/missing.js", String.class).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void 인코딩된_api_경로로_인증을_우회할_수_없다() {
    // %61 = 'a'. URI 문자열 접두어로 /api/를 거르면 이 요청은 허용되고, MVC는 디코딩해 보호된 컨트롤러로 보낸다.
    // 실제 존재하는 보호 엔드포인트로 확인해야 우회를 잡는다 (URI 객체라 TestRestTemplate이 다시 인코딩하지 않음).
    for (String path :
        List.of(
            "/%61pi/v1/me/enrollments",
            "/%61pi/v1/enrollments/1", "/%61pi/v1/admin/sessions/1/roster")) {
      ResponseEntity<String> encoded =
          rest.getForEntity(java.net.URI.create(rest.getRootUri() + path), String.class);
      assertThat(encoded.getStatusCode()).as(path).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
    assertThat(rest.getForEntity("/api/v1/me/enrollments", String.class).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/mfe/course/assets/..%2f..%2fshell/index.html",
        "/assets/../../x",
        "/mfe/..%2f..%2fsecret.txt",
        "/assets/..%2f..%2f..%2fsecret.txt",
        "/mfe/course/assets/%2e%2e/%2e%2e/%2e%2e/secret.txt"
      })
  void 경로_탈출은_200으로_서비스되지_않는다(String path) {
    ResponseEntity<String> res =
        rest.getForEntity(java.net.URI.create(rest.getRootUri() + path), String.class);
    assertThat(res.getStatusCode().value()).isIn(400, 404);
    assertThat(String.valueOf(res.getBody())).doesNotContain(SECRET);
  }

  @ParameterizedTest
  @ValueSource(strings = {"/mfe/course/remoteEntry.js", "/index.html"})
  void 진입_파일은_If_Modified_Since로_304를_내지_않는다(String path) throws IOException {
    Path file =
        path.equals("/index.html")
            ? webRoot.resolve("shell/index.html")
            : webRoot.resolve("mfe/course/remoteEntry.js");
    Files.setLastModifiedTime(file, java.nio.file.attribute.FileTime.fromMillis(1_000_000_000L));
    HttpHeaders headers = new HttpHeaders();
    headers.setIfModifiedSince(System.currentTimeMillis());
    ResponseEntity<String> res =
        rest.exchange(
            path, org.springframework.http.HttpMethod.GET, new HttpEntity<>(headers), String.class);
    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(res.getBody()).isNotEmpty();
    assertThat(res.getHeaders().getLastModified()).isEqualTo(-1);
  }

  @Test
  void 진입_파일은_내용_ETag로_검증한다() throws IOException {
    String path = "/mfe/course/remoteEntry.js";
    Path file = webRoot.resolve("mfe/course/remoteEntry.js");
    Files.writeString(file, "console.log('v1');");
    ResponseEntity<String> first = rest.getForEntity(path, String.class);
    String etag = first.getHeaders().getETag();
    assertThat(etag).isNotBlank();

    assertThat(exchangeWithIfNoneMatch(path, etag).getStatusCode())
        .isEqualTo(HttpStatus.NOT_MODIFIED);

    // 내용을 바꾸고 mtime은 예전으로 돌린다 (롤백 상황)
    Files.writeString(file, "console.log('v0');");
    Files.setLastModifiedTime(file, java.nio.file.attribute.FileTime.fromMillis(1_000_000_000L));
    ResponseEntity<String> after = exchangeWithIfNoneMatch(path, etag);
    assertThat(after.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(after.getBody()).isEqualTo("console.log('v0');");
  }

  private ResponseEntity<String> exchangeWithIfNoneMatch(String path, String etag) {
    HttpHeaders headers = new HttpHeaders();
    headers.setIfNoneMatch(etag);
    return rest.exchange(
        path, org.springframework.http.HttpMethod.GET, new HttpEntity<>(headers), String.class);
  }

  @ParameterizedTest
  @ValueSource(strings = {"/mfe/course.prev/remoteEntry.js", "/mfe/course.broken/assets/x.js"})
  void 롤백_백업_폴더는_서비스되지_않는다(String path) {
    assertThat(rest.getForEntity(path, String.class).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void api_밖의_POST는_거부된다() {
    ResponseEntity<String> res = rest.postForEntity("/courses", "{}", String.class);
    assertThat(res.getStatusCode().is2xxSuccessful()).isFalse();
    assertThat(res.getStatusCode().value()).isIn(401, 403);
  }

  @Test
  void 알_수_없는_경로는_404() {
    assertThat(rest.getForEntity("/some/unknown/path", String.class).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }
}
