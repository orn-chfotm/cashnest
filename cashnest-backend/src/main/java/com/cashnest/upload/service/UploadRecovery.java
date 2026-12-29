package com.cashnest.upload.service;

import com.cashnest.upload.domain.UploadFailureCode;
import com.cashnest.upload.repository.UploadQueryRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

/**
 * 재시작 정리. 방금 접수한 업로드를 실패로 바꾸지 않도록 웹 서버가 요청을 받기 전에 실행한다. BE 1대가 전제다.
 */
@Component
@RequiredArgsConstructor
public class UploadRecovery implements SmartInitializingSingleton {

    private static final Logger log = LoggerFactory.getLogger(UploadRecovery.class);

    private final UploadQueryRepository uploadQueryRepository;
    private final UploadTransitions uploadTransitions;

    @Override
    public void afterSingletonsInstantiated() {
        recover();
    }

    /**
     * 진행 중인 업로드를 SERVER_STOPPED로 바꾸고 바꾼 건수를 돌려준다. 업로드마다 트랜잭션이 따로이며, 하나가
     * 실패해도 나머지를 계속하고 예외를 던지지 않는다.
     */
    public int recover() {
        int recovered = 0;
        for (Long uploadId : uploadQueryRepository.findActiveIds()) {
            try {
                if (uploadTransitions.fail(uploadId, UploadFailureCode.SERVER_STOPPED)) {
                    recovered++;
                }
            } catch (RuntimeException e) {
                log.error("upload recovery failed uploadId={} exception={}", uploadId, e.getClass().getSimpleName());
            }
        }
        return recovered;
    }
}
