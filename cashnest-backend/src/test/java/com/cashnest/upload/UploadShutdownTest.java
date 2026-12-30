package com.cashnest.upload;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.upload.domain.DuplicateCheck;
import com.cashnest.upload.dto.UploadResponse;
import com.cashnest.upload.service.UploadWork;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.annotation.DirtiesContext;

/** 업로드 처리 규칙 3의 종료: 실행기가 닫히는 중이면 상태를 바꾸지 않는다. 실행기를 닫으므로 context를 버린다. */
@ExtendWith(OutputCaptureExtension.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class UploadShutdownTest extends UploadTestSupport {

    /** 중단될 때까지 기다린 뒤 then의 결과를 돌려준다. */
    private static UploadWork untilInterrupted(CountDownLatch started,
            Supplier<com.cashnest.upload.service.UploadResult> then) {
        return active -> {
            started.countDown();
            try {
                new CountDownLatch(1).await(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                return then.get();
            }
            throw new AssertionError("중단되지 않았다");
        };
    }

    private void closeQueue() {
        queue.destroy();
        assertThat(queue.isShuttingDown()).isTrue();
        assertThat(queue.awaitTermination(TIMEOUT)).isTrue();
    }

    @Test
    @DisplayName("shutdownNow의 중단으로 난 예외는 실패로 기록하지 않고 대기 작업은 시작하지 않는다")
    void interruptionIsNotRecordedAsFailure() throws Exception {
        long running = newUserId();
        long waiting = newUserId();
        CountDownLatch started = new CountDownLatch(1);
        UploadResponse first = accept(running, aiDraft(untilInterrupted(started, () -> {
            throw new IllegalStateException("interrupted");
        })));
        await(started);
        FakeWork queued = gated();
        UploadResponse second = accept(waiting, aiDraft(queued));

        closeQueue();

        assertThat(statusOf(first.id())).isEqualTo("PROCESSING");
        assertThat(statusOf(second.id())).isEqualTo("QUEUED");
        assertThat(used(running)).isEqualTo(1);
        assertThat(used(waiting)).isEqualTo(1);
        assertThat(queued.calls).hasValue(0);
    }

    @Test
    @DisplayName("닫히는 중에 난 예외는 처리 오류의 로그를 남기지 않는다")
    void interruptionLeavesNoErrorLog(CapturedOutput output) throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        accept(newUserId(), aiDraft(untilInterrupted(started, () -> {
            throw new IllegalStateException("interrupted");
        })));
        await(started);

        closeQueue();

        assertThat(output.getAll().lines().filter(line -> line.contains(" ERROR "))).isEmpty();
    }

    @Test
    @DisplayName("닫히는 중에 작업이 결과를 돌려줘도 상태를 바꾸지 않는다")
    void resultsDuringShutdownAreIgnored() throws Exception {
        long userId = newUserId();
        CountDownLatch started = new CountDownLatch(1);
        UploadResponse response = accept(userId,
                aiDraft(untilInterrupted(started, () -> completed(DuplicateCheck.DONE))));
        await(started);

        closeQueue();

        assertThat(statusOf(response.id())).isEqualTo("PROCESSING");
        assertThat(used(userId)).isEqualTo(1);
    }
}
