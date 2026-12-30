package com.cashnest.upload.file;

import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.upload.code.UploadExceptionCode;
import com.cashnest.upload.config.UploadProperties;
import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 서버 전체에서 동시에 하는 xlsx 읽기를 {@code cashnest.upload.xlsx-read-concurrency}개까지로 막는 자리. 큰 엑셀이
 * 겹치면 메모리가 모자랄 수 있다.
 */
@Component
public class XlsxReadGate {

    private static final Duration WAIT_LIMIT = Duration.ofSeconds(10);

    // 자리는 이 JVM 안에서만 센다. BE 1대가 전제다
    private final Semaphore slot;
    private final Duration waitLimit;

    @Autowired
    public XlsxReadGate(UploadProperties properties) {
        this(properties.xlsxReadConcurrency(), WAIT_LIMIT);
    }

    XlsxReadGate(int slots, Duration waitLimit) {
        this.slot = new Semaphore(slots, true);
        this.waitLimit = waitLimit;
    }

    Duration waitLimit() {
        return waitLimit;
    }

    /**
     * 자리를 얻어 작업을 실행하고, 작업이 끝나면 자리를 돌려준다.
     *
     * @throws ApplicationException {@code UPLOAD_QUEUE_FULL}: 대기 시간 안에 자리를 얻지 못하거나
     *         기다리다 인터럽트될 때
     */
    <T> T run(Callable<T> task) throws Exception {
        acquire();
        try {
            return task.call();
        } finally {
            slot.release();
        }
    }

    private void acquire() {
        try {
            if (slot.tryAcquire(waitLimit.toNanos(), TimeUnit.NANOSECONDS)) {
                return;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        throw new ApplicationException(UploadExceptionCode.UPLOAD_QUEUE_FULL);
    }
}
