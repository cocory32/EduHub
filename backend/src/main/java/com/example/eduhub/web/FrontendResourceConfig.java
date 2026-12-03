package com.example.eduhub.web;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** web-root 아래 shell/·mfe/ 정적 파일을 서비스한다. 진입 파일은 no-cache(내용 ETag로만 검증), 해시 asset은 1년 immutable. */
@Configuration
@ConditionalOnExpression("!'${eduhub.web-root:}'.isBlank()")
public class FrontendResourceConfig implements WebMvcConfigurer {

  private static final Logger log = LoggerFactory.getLogger(FrontendResourceConfig.class);

  private final String root;

  public FrontendResourceConfig(@Value("${eduhub.web-root}") String webRoot) {
    String uri = Path.of(webRoot).toAbsolutePath().normalize().toUri().toString();
    this.root = uri.endsWith("/") ? uri : uri + "/";
    Path absolute = Path.of(webRoot).toAbsolutePath().normalize();
    log.info("화면 서비스 web-root: {}", absolute);
    if (!Files.exists(absolute.resolve("shell/index.html"))) {
      log.warn("{}/shell/index.html이 없습니다. 화면 경로는 404가 됩니다 (프론트 배포 확인).", absolute);
    }
  }

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    CacheControl immutable = CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic().immutable();
    // 진입 파일은 Last-Modified로 검증하지 않는다. 롤백이 예전 mtime의 파일을 복원하면 304가 나와
    // 브라우저가 롤백 전 파일을 계속 쓰기 때문이다. 내용 해시 ETag로만 검증한다.
    registry
        .addResourceHandler("/index.html", "/*.js")
        .addResourceLocations(root + "shell/")
        .setCacheControl(CacheControl.noCache())
        .setUseLastModified(false)
        .setEtagGenerator(FrontendResourceConfig::contentEtag);
    registry
        .addResourceHandler("/assets/**")
        .addResourceLocations(root + "shell/assets/")
        .setCacheControl(immutable);
    // course.prev 같은 롤백 백업 폴더가 노출되지 않게 앱을 하나씩 명시한다.
    // 여러 구간의 리터럴 패턴은 Spring이 리소스 경로를 비워 404가 되므로 {entry:...} 변수 패턴을 쓴다.
    for (String app : new String[] {"course", "enrollment"}) {
      registry
          .addResourceHandler("/mfe/" + app + "/{entry:remoteEntry\\.js}")
          .addResourceLocations(root + "mfe/" + app + "/")
          .setCacheControl(CacheControl.noCache())
          .setUseLastModified(false)
          .setEtagGenerator(FrontendResourceConfig::contentEtag);
      registry
          .addResourceHandler("/mfe/" + app + "/assets/**")
          .addResourceLocations(root + "mfe/" + app + "/assets/")
          .setCacheControl(immutable);
    }
  }

  private static String contentEtag(Resource resource) {
    try (InputStream in = resource.getInputStream()) {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] buf = new byte[8192];
      int n;
      while ((n = in.read(buf)) > 0) {
        digest.update(buf, 0, n);
      }
      return "\"" + HexFormat.of().formatHex(digest.digest()) + "\"";
    } catch (IOException | NoSuchAlgorithmException e) {
      return null;
    }
  }
}
