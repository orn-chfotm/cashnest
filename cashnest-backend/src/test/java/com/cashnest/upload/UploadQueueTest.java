package com.cashnest.upload;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.upload.config.UploadConfig;
import com.cashnest.upload.config.UploadProperties;
import com.cashnest.upload.service.UploadQueue;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** 실행기와 설정 값. Spring context 없이 확인한다. */
class UploadQueueTest {

    private final CountDownLatch gate = new CountDownLatch(1);
    private final List<Long> order = new CopyOnWriteArrayList<>();
    private UploadQueue queue;

    @AfterEach
    void close() {
        gate.countDown();
        if (queue != null) {
            queue.destroy();
        }
    }

    /** 시작을 알리고 gate가 열릴 때까지 기다리는 작업. */
    private Runnable blocking(long id, CountDownLatch started) {
        return () -> {
            started.countDown();
            UploadTestSupport.await(gate);
            order.add(id);
        };
    }

    private Runnable recording(long id, CountDownLatch done) {
        return () -> {
            order.add(id);
            done.countDown();
        };
    }

    @Test
    @DisplayName("동시 1개, 대기 자리만큼만 받고 접수 순서대로 처리하며 뺀 작업의 자리는 바로 비워진다")
    void processesInOrderWithBoundedWaiting() {
        queue = new UploadQueue(new UploadProperties(1, 2, 1));
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(2);

        assertThat(queue.offer(1L, blocking(1, started))).isTrue();
        UploadTestSupport.await(started);
        assertThat(queue.offer(2L, recording(2, done))).isTrue();
        assertThat(queue.offer(3L, recording(3, done))).isTrue();
        assertThat(queue.offer(4L, recording(4, done))).isFalse();
        queue.remove(2L);
        queue.remove(999L);
        assertThat(queue.offer(5L, recording(5, done))).isTrue();
        assertThat(order).isEmpty();

        gate.countDown();
        UploadTestSupport.await(done);
        assertThat(order).containsExactly(1L, 3L, 5L);
    }

    @Test
    @DisplayName("동시 처리 수 설정만큼 함께 실행하고 스레드는 daemon이다")
    void runsUpToTheConfiguredConcurrency() {
        queue = new UploadQueue(new UploadProperties(2, 1, 1));
        CountDownLatch started = new CountDownLatch(2);
        List<Boolean> daemons = new CopyOnWriteArrayList<>();
        for (long id = 1; id <= 2; id++) {
            long jobId = id;
            assertThat(queue.offer(jobId, () -> {
                daemons.add(Thread.currentThread().isDaemon());
                blocking(jobId, started).run();
            })).isTrue();
        }

        UploadTestSupport.await(started);
        assertThat(daemons).containsExactly(true, true);
    }

    @Test
    @DisplayName("닫으면 실행 중 작업을 중단하고 대기 작업을 버리며 더 받지 않는다")
    void destroyInterruptsAndRejects() {
        queue = new UploadQueue(new UploadProperties(1, 2, 1));
        CountDownLatch started = new CountDownLatch(1);
        assertThat(queue.offer(1L, blocking(1, started))).isTrue();
        UploadTestSupport.await(started);
        assertThat(queue.offer(2L, recording(2, new CountDownLatch(1)))).isTrue();

        queue.destroy();

        assertThat(queue.isShuttingDown()).isTrue();
        assertThat(queue.awaitTermination(Duration.ofSeconds(10))).isTrue();
        assertThat(queue.offer(3L, () -> { })).isFalse();
        assertThat(order).isEmpty();
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(UploadConfig.class);

    @Test
    @DisplayName("설정 기본값은 동시 1, 대기 10, 엑셀 동시 읽기 1이다")
    void defaultProperties() {
        runner.run(context -> assertThat(context.getBean(UploadProperties.class))
                .isEqualTo(new UploadProperties(1, 10, 1)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"cashnest.upload.concurrency=0", "cashnest.upload.queue-capacity=0",
            "cashnest.upload.concurrency=-1", "cashnest.upload.xlsx-read-concurrency=0",
            "cashnest.upload.xlsx-read-concurrency=-1"})
    @DisplayName("1 미만이면 기동이 실패한다")
    void valuesBelowOneFailStartup(String property) {
        runner.withPropertyValues(property).run(context -> assertThat(context).hasFailed()
                .getFailure().rootCause().hasMessageContaining("xlsx-read-concurrency"));
    }
}
