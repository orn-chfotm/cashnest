package com.cashnest.upload.service;

import com.cashnest.upload.config.UploadProperties;
import java.time.Duration;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;

/** 업로드를 뒤에서 처리하는 실행기. 접수한 순서대로 처리하며 스레드는 daemon이다. */
@Component
public class UploadQueue implements DisposableBean {

    private final ThreadPoolExecutor executor;

    public UploadQueue(UploadProperties properties) {
        this.executor = new ThreadPoolExecutor(properties.concurrency(), properties.concurrency(),
                0, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(properties.queueCapacity()),
                Thread.ofPlatform().daemon().name("upload-", 1).factory());
    }

    /** 작업을 넘긴다. 자리가 없거나 닫히는 중이면 false. */
    public boolean offer(Long uploadId, Runnable work) {
        try {
            // submit은 작업을 FutureTask로 감싸 id로 찾을 수 없으므로 execute를 쓴다
            executor.execute(new UploadJob(uploadId, work));
            return true;
        } catch (RejectedExecutionException e) {
            return false;
        }
    }

    /** 기다리는 작업을 빼서 자리를 비운다. 이미 시작했으면 아무 일도 하지 않는다. */
    public void remove(Long uploadId) {
        executor.getQueue().removeIf(task -> task instanceof UploadJob job && job.uploadId().equals(uploadId));
    }

    /** 닫히는 중이면 true. */
    public boolean isShuttingDown() {
        return executor.isShutdown();
    }

    /** 닫은 뒤 작업 스레드가 끝날 때까지 기다린다. */
    public boolean awaitTermination(Duration timeout) {
        try {
            return executor.awaitTermination(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public void destroy() {
        executor.shutdownNow();
    }

    private record UploadJob(Long uploadId, Runnable work) implements Runnable {

        @Override
        public void run() {
            work.run();
        }
    }
}
