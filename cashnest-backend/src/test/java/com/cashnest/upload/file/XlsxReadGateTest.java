package com.cashnest.upload.file;

import static com.cashnest.upload.file.XlsxReadGateFixtures.LIMIT;
import static com.cashnest.upload.file.XlsxReadGateFixtures.await;
import static com.cashnest.upload.file.XlsxReadGateFixtures.awaitWaitingAtGate;
import static com.cashnest.upload.file.XlsxReadGateFixtures.awaitWaitingOrFinished;
import static com.cashnest.upload.file.XlsxReadGateFixtures.occupy;
import static com.cashnest.upload.file.XlsxReadGateFixtures.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.upload.code.UploadExceptionCode;
import com.cashnest.upload.config.UploadConfig;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class XlsxReadGateTest {

    private static final Duration SHORT = Duration.ofMillis(100);

    private final ApplicationContextRunner productionRunner = new ApplicationContextRunner()
            .withUserConfiguration(UploadConfig.class, XlsxReadGate.class);

    @Test
    void onlyOneTaskRunsAtATime() throws Exception {
        XlsxReadGate gate = new XlsxReadGate(1, LIMIT);
        AtomicInteger inside = new AtomicInteger();
        AtomicInteger maxInside = new AtomicInteger();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Callable<Object> work = () -> {
            maxInside.accumulateAndGet(inside.incrementAndGet(), Math::max);
            entered.countDown();
            await(release);
            inside.decrementAndGet();
            return null;
        };
        List<FutureTask<Object>> tasks = new ArrayList<>();
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            tasks.add(new FutureTask<>(() -> gate.run(work)));
        }
        try {
            threads.add(start(tasks.get(0)));
            await(entered);
            tasks.stream().skip(1).forEach(task -> threads.add(start(task)));
            threads.stream().skip(1).forEach(XlsxReadGateFixtures::awaitWaitingOrFinished);

            assertThat(maxInside.get()).isEqualTo(1);
        } finally {
            release.countDown();
        }
        for (FutureTask<Object> task : tasks) {
            task.get(LIMIT.toSeconds(), TimeUnit.SECONDS);
        }
        assertThat(maxInside.get()).isEqualTo(1);
    }

    @Test
    void waitingTaskRunsWhenTheSlotIsFreed() throws Exception {
        XlsxReadGate gate = new XlsxReadGate(1, LIMIT);
        FutureTask<String> waiter = new FutureTask<>(() -> gate.run(() -> "done"));
        try (var held = occupy(gate)) {
            awaitWaitingAtGate(start(waiter));
            assertThat(waiter.isDone()).isFalse();
        }

        assertThat(waiter.get(LIMIT.toSeconds(), TimeUnit.SECONDS)).isEqualTo("done");
    }

    @Test
    void rejectsWhileTheSlotStaysTakenAndKeepsOneSlot() throws Exception {
        XlsxReadGate gate = new XlsxReadGate(1, SHORT);
        AtomicBoolean ran = new AtomicBoolean();
        try (var held = occupy(gate)) {
            assertQueueFull(gate, ran);
            assertQueueFull(gate, ran);
        }
        // 거절한 쪽이 자리를 돌려주었다면 아래 작업이 실행된다
        try (var held = occupy(gate)) {
            assertQueueFull(gate, ran);
        }
        assertThat(ran).isFalse();
    }

    static List<Throwable> failures() {
        return List.of(new ApplicationException(UploadExceptionCode.UPLOAD_ROW_LIMIT_EXCEEDED),
                new IOException("fake"), new OutOfMemoryError("fake"));
    }

    @ParameterizedTest
    @MethodSource("failures")
    void slotIsReturnedWhenTheTaskThrows(Throwable failure) throws Exception {
        XlsxReadGate gate = new XlsxReadGate(1, SHORT);

        Throwable thrown = catchThrowable(() -> gate.run(() -> {
            if (failure instanceof Error error) {
                throw error;
            }
            throw (Exception) failure;
        }));

        assertThat(thrown).isSameAs(failure);
        assertThat(gate.run(() -> "next")).isEqualTo("next");
        AtomicBoolean ran = new AtomicBoolean();
        try (var held = occupy(gate)) {
            assertQueueFull(gate, ran);
        }
        assertThat(ran).isFalse();
    }

    @Test
    void interruptedWaiterIsRejectedAndKeepsTheInterruptFlagAndSlotCount() throws Exception {
        XlsxReadGate gate = new XlsxReadGate(1, LIMIT);
        AtomicBoolean ran = new AtomicBoolean();
        AtomicBoolean interrupted = new AtomicBoolean();
        FutureTask<Throwable> waiter = new FutureTask<>(() -> {
            Throwable thrown = catchThrowable(() -> gate.run(() -> ran.getAndSet(true)));
            interrupted.set(Thread.currentThread().isInterrupted());
            return thrown;
        });
        try (var held = occupy(gate)) {
            Thread thread = start(waiter);
            awaitWaitingAtGate(thread);
            thread.interrupt();

            assertQueueFullException(waiter.get(LIMIT.toSeconds(), TimeUnit.SECONDS));
            assertThat(interrupted).isTrue();
            assertThat(ran).isFalse();
        }
        // 인터럽트된 쪽이 자리를 돌려주었다면 아래의 두 번째 작업이 기다리지 않는다
        FutureTask<String> next = new FutureTask<>(() -> gate.run(() -> "next"));
        try (var held = occupy(gate)) {
            awaitWaitingAtGate(start(next));
        }
        assertThat(next.get(LIMIT.toSeconds(), TimeUnit.SECONDS)).isEqualTo("next");
    }

    @Test
    void twoSlotsRunTwoTasksAtATimeAndTheThirdWaits() throws Exception {
        XlsxReadGate gate = new XlsxReadGate(2, LIMIT);
        AtomicInteger inside = new AtomicInteger();
        AtomicInteger maxInside = new AtomicInteger();
        CountDownLatch entered = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);
        Callable<Object> work = () -> {
            maxInside.accumulateAndGet(inside.incrementAndGet(), Math::max);
            entered.countDown();
            await(release);
            inside.decrementAndGet();
            return null;
        };
        List<FutureTask<Object>> tasks = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            tasks.add(new FutureTask<>(() -> gate.run(work)));
        }
        try {
            start(tasks.get(0));
            start(tasks.get(1));
            await(entered);
            tasks.stream().skip(2).forEach(task -> awaitWaitingAtGate(start(task)));

            assertThat(maxInside.get()).isEqualTo(2);
        } finally {
            release.countDown();
        }
        for (FutureTask<Object> task : tasks) {
            task.get(LIMIT.toSeconds(), TimeUnit.SECONDS);
        }
        assertThat(maxInside.get()).isEqualTo(2);
    }

    @Test
    void twoSlotsStayTwoAfterRejectionsAndFailures() throws Exception {
        XlsxReadGate gate = new XlsxReadGate(2, SHORT);
        AtomicBoolean ran = new AtomicBoolean();
        try (var first = occupy(gate); var second = occupy(gate)) {
            assertQueueFull(gate, ran);
            assertQueueFull(gate, ran);
        }
        catchThrowable(() -> gate.run(() -> {
            throw new IOException("fake");
        }));
        try (var first = occupy(gate); var second = occupy(gate)) {
            assertQueueFull(gate, ran);
        }
        assertThat(ran).isFalse();
    }

    @Test
    void productionBeanHasOneSlotByDefaultAndWaitsTenSeconds() {
        productionRunner.run(context -> {
            XlsxReadGate gate = context.getBean(XlsxReadGate.class);
            assertThat(gate.waitLimit()).isEqualTo(Duration.ofSeconds(10));
            FutureTask<String> second = new FutureTask<>(() -> gate.run(() -> "second"));
            try (var first = occupy(gate)) {
                awaitWaitingAtGate(start(second));
            }
            assertThat(second.get(LIMIT.toSeconds(), TimeUnit.SECONDS)).isEqualTo("second");
        });
    }

    @Test
    void productionBeanFollowsTheConfiguredSlotCount() {
        productionRunner.withPropertyValues("cashnest.upload.xlsx-read-concurrency=2").run(context -> {
            XlsxReadGate gate = context.getBean(XlsxReadGate.class);
            assertThat(gate.waitLimit()).isEqualTo(Duration.ofSeconds(10));
            FutureTask<String> third = new FutureTask<>(() -> gate.run(() -> "third"));
            try (var first = occupy(gate); var second = occupy(gate)) {
                awaitWaitingAtGate(start(third));
            }
            assertThat(third.get(LIMIT.toSeconds(), TimeUnit.SECONDS)).isEqualTo("third");
        });
    }

    private static void assertQueueFull(XlsxReadGate gate, AtomicBoolean ran) {
        assertQueueFullException(catchThrowable(() -> gate.run(() -> ran.getAndSet(true))));
    }

    private static void assertQueueFullException(Throwable thrown) {
        assertThat(thrown).isInstanceOfSatisfying(ApplicationException.class,
                e -> assertThat(e.getExceptionCode()).isEqualTo(UploadExceptionCode.UPLOAD_QUEUE_FULL));
    }
}
