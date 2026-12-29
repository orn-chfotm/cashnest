package com.cashnest.upload.file;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

/** xlsx 읽기 자리 테스트의 도움. 모든 대기에 상한을 두고 {@code Thread.sleep}으로 순서를 맞추지 않는다. */
public final class XlsxReadGateFixtures {

    public static final Duration LIMIT = Duration.ofSeconds(10);

    private XlsxReadGateFixtures() {
    }

    /** 다른 스레드가 자리를 차지한다. 돌려준 값을 닫으면 자리를 비운다. */
    public static Held occupy(XlsxReadGate gate) {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        FutureTask<Void> task = new FutureTask<>(() -> gate.run(() -> {
            entered.countDown();
            await(release);
            return null;
        }));
        start(task);
        await(entered);
        return new Held(release, task);
    }

    public static final class Held implements AutoCloseable {

        private final CountDownLatch release;
        private final FutureTask<Void> task;

        private Held(CountDownLatch release, FutureTask<Void> task) {
            this.release = release;
            this.task = task;
        }

        @Override
        public void close() throws Exception {
            release.countDown();
            task.get(LIMIT.toSeconds(), TimeUnit.SECONDS);
        }
    }

    public static Thread start(Runnable task) {
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    public static void await(CountDownLatch latch) {
        try {
            if (!latch.await(LIMIT.toSeconds(), TimeUnit.SECONDS)) {
                throw new AssertionError("정한 시간 안에 신호가 오지 않았다");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted");
        }
    }

    /** 스레드가 자리를 기다리게 될 때까지 기다린다. 기다리지 않고 끝나면 실패다. */
    public static void awaitWaitingAtGate(Thread thread) {
        awaitWaitingOrFinished(thread);
        assertThat(isWaitingAtGate(thread)).as("자리를 기다려야 한다").isTrue();
    }

    /** 스레드가 자리를 기다리거나 끝날 때까지 기다린다. */
    static void awaitWaitingOrFinished(Thread thread) {
        long deadline = System.nanoTime() + LIMIT.toNanos();
        while (!isWaitingAtGate(thread) && thread.getState() != Thread.State.TERMINATED
                && System.nanoTime() < deadline) {
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(1));
        }
    }

    private static boolean isWaitingAtGate(Thread thread) {
        if (thread.getState() != Thread.State.TIMED_WAITING) {
            return false;
        }
        StackTraceElement[] stack = thread.getStackTrace();
        return Arrays.stream(stack).anyMatch(frame -> frame.getClassName().equals(XlsxReadGate.class.getName()))
                && Arrays.stream(stack).anyMatch(frame -> frame.getClassName().equals(Semaphore.class.getName()));
    }
}
