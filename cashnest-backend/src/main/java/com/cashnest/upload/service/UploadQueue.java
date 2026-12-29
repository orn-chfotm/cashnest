package com.cashnest.upload.service;

import com.cashnest.upload.config.UploadProperties;
import java.time.Duration;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;

/** 업로드를 뒤에서 처리하는 실행기. */
@Component
public class UploadQueue implements DisposableBean {

    public UploadQueue(UploadProperties properties) {
    }

    /** 작업을 넘긴다. 자리가 없으면 false. */
    public boolean offer(Long uploadId, Runnable work) {
        return false;
    }

    /** 기다리는 작업을 빼서 자리를 비운다. 이미 시작했으면 아무 일도 하지 않는다. */
    public void remove(Long uploadId) {
    }

    /** 닫히는 중이면 true. */
    public boolean isShuttingDown() {
        return false;
    }

    /** 닫은 뒤 작업 스레드가 끝날 때까지 기다린다. */
    public boolean awaitTermination(Duration timeout) {
        return false;
    }

    @Override
    public void destroy() {
    }
}
