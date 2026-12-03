package com.example.eduhub.notification.config;

import java.util.concurrent.RejectedExecutionHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 알림 리스너를 별도 스레드에서 실행한다 (FR-09).
 *
 * <p>AFTER_COMMIT 콜백은 신청 트랜잭션의 DB 커넥션을 아직 반납하기 전에 실행된다. 같은 스레드에서 REQUIRES_NEW로 커넥션을 하나 더 요청하면, 동시
 * 요청이 풀 크기를 넘을 때 모두 두 번째 커넥션을 기다리며 서로 막힌다. 비동기로 돌리면 요청 스레드가 커넥션을 먼저 반납한다.
 *
 * <p>주의: 이 Executor 빈 때문에 Boot 기본 applicationTaskExecutor가 만들어지지 않는다. 한정자 없는 @Async는 이 실행기(버림 정책)를
 * 쓰게 되므로 다른 비동기 작업은 별도 실행기를 정의하고 이름으로 지정한다.
 */
@Configuration
@EnableAsync
public class NotificationAsyncConfig {

  private static final Logger log = LoggerFactory.getLogger(NotificationAsyncConfig.class);

  @Bean(name = "notificationExecutor")
  public ThreadPoolTaskExecutor notificationExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(2);
    executor.setMaxPoolSize(4);
    executor.setQueueCapacity(500);
    executor.setThreadNamePrefix("notification-");
    executor.setWaitForTasksToCompleteOnShutdown(true);
    executor.setAwaitTerminationSeconds(10);
    // 큐가 차면 신청 스레드를 막지 않고 알림을 버린다. 알림은 부가 기능이다.
    RejectedExecutionHandler discard =
        (task, pool) -> log.warn("notification rejected: executor queue full or shutting down");
    executor.setRejectedExecutionHandler(discard);
    return executor;
  }
}
