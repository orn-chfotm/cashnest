package com.cashnest.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.ai.code.AiExceptionCode;
import com.cashnest.ai.domain.AiFeature;
import com.cashnest.global.error.exception.ApplicationException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 데이터 모델 §7 동시성 테스트. 요청 10개는 Hikari 기본 풀(10) 안이며 REQUIRES_NEW는 바깥 연결 없이 하나씩 쓴다. */
class AiUsageConcurrencyTest extends AiTestSupport {

    private static final int REQUESTS = 10;

    private record Outcome(int succeeded, int limitExceeded, List<Throwable> unexpected) {
    }

    /** 요청들을 latch로 한꺼번에 출발시킨다. 모든 대기에는 시간 제한이 있다. */
    private Outcome consumeAtOnce(long userId, AiFeature feature) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(REQUESTS);
        try {
            CountDownLatch ready = new CountDownLatch(REQUESTS);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Throwable>> futures = new ArrayList<>();
            for (int i = 0; i < REQUESTS; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        return new AssertionError("출발 신호를 받지 못했다");
                    }
                    try {
                        aiUsageService.consume(userId, feature);
                        return null;
                    } catch (Throwable e) {
                        return e;
                    }
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            int succeeded = 0;
            int limitExceeded = 0;
            List<Throwable> unexpected = new ArrayList<>();
            for (Future<Throwable> future : futures) {
                Throwable error = future.get(30, TimeUnit.SECONDS);
                if (error == null) {
                    succeeded++;
                } else if (error instanceof ApplicationException e
                        && e.getExceptionCode() == AiExceptionCode.AI_USAGE_LIMIT_EXCEEDED) {
                    limitExceeded++;
                } else {
                    unexpected.add(error);
                }
            }
            return new Outcome(succeeded, limitExceeded, unexpected);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    @DisplayName("(5) 남은 횟수 1에서 동시 요청 10개: 1개 성공, 9개 429, 사용량은 한도")
    void onlyOneOfTenConcurrentRequestsTakesTheLastUse() throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.REPORT, "2026-12-01", 4);

        Outcome outcome = consumeAtOnce(userId, AiFeature.REPORT);

        assertThat(outcome.unexpected()).isEmpty();
        assertThat(outcome.succeeded()).isEqualTo(1);
        assertThat(outcome.limitExceeded()).isEqualTo(9);
        assertThat(usageRows(userId)).containsExactly("REPORT|2026-12-01|5");
    }

    @Test
    @DisplayName("(6) 행이 없을 때 동시 첫 요청 10개(한도 5): 5개 성공, 5개 429, 행 1개")
    void concurrentFirstRequestsSucceedUpToTheLimitWithASingleRow() throws Exception {
        long userId = newUserId();

        Outcome outcome = consumeAtOnce(userId, AiFeature.REPORT);

        assertThat(outcome.unexpected()).isEmpty();
        assertThat(outcome.succeeded()).isEqualTo(5);
        assertThat(outcome.limitExceeded()).isEqualTo(5);
        assertThat(usageRows(userId)).containsExactly("REPORT|2026-12-01|5");
    }
}
