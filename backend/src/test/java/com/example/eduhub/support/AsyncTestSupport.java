package com.example.eduhub.support;

import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/** 비동기 실행기(예: 알림 리스너)가 할 일을 모두 끝낼 때까지 기다리는 테스트 공용 헬퍼. 데이터를 지우거나 "0건"을 단언하기 전에 쓴다. */
public final class AsyncTestSupport {

  private AsyncTestSupport() {}

  /**
   * 제출된 작업이 모두 완료될 때까지 최대 10초 기다린다.
   *
   * <p>"큐가 비고 활성 스레드 0"으로 판단하면, 새 워커가 첫 작업을 받아 시작하는 순간이나 큐에서 꺼낸 직후처럼 작업이 남았는데도 조건이 참인 틈이 있다. 그래서 제출
   * 수와 완료 수를 비교한다.
   */
  public static void settle(ThreadPoolTaskExecutor executor) {
    ThreadPoolExecutor pool = executor.getThreadPoolExecutor();
    await()
        .atMost(Duration.ofSeconds(10))
        .until(() -> pool.getTaskCount() == pool.getCompletedTaskCount());
  }
}
