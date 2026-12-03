package com.example.eduhub.common.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 현재 시각을 주입받게 해서 날짜 규칙(예: 취소 기한)을 테스트에서 고정할 수 있게 한다.
 *
 * <p>날짜 규칙(D-01)은 한국 시간 기준이다. 서버 시간대(예: UTC)에 따라 날짜가 바뀌지 않도록 시간대를 고정한다.
 */
@Configuration
public class ClockConfig {

  public static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Seoul");

  @Bean
  public Clock clock() {
    return Clock.system(BUSINESS_ZONE);
  }
}
