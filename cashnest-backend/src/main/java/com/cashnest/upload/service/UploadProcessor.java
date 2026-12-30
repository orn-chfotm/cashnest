package com.cashnest.upload.service;

import com.cashnest.ai.code.AiExceptionCode;
import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.upload.domain.UploadFailureCode;
import com.cashnest.upload.domain.UploadSourceType;
import com.cashnest.upload.repository.UploadQueryRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** 접수한 업로드를 실행기에 넘기고, 작업 스레드에서 결과에 맞게 상태를 바꾼다. */
@Component
@RequiredArgsConstructor
public class UploadProcessor {

    private static final Logger log = LoggerFactory.getLogger(UploadProcessor.class);

    private final UploadQueue uploadQueue;
    private final UploadTransitions uploadTransitions;
    private final UploadQueryRepository uploadQueryRepository;

    /** 작업을 실행기에 넘긴다. 업로드 행을 커밋한 뒤에 부른다. 자리가 없으면 false. */
    public boolean submit(Long uploadId, UploadSourceType sourceType, UploadWork work) {
        if (!uploadQueue.offer(uploadId, () -> process(uploadId, sourceType, work))) {
            return false;
        }
        // 취소는 커밋 뒤에 remove를 부르므로, 넣은 뒤에 확인하면 어느 쪽이 늦어도 지운 작업이 남지 않는다
        if (!uploadQueryRepository.isActive(uploadId)) {
            uploadQueue.remove(uploadId);
        }
        return true;
    }

    private void process(Long uploadId, UploadSourceType sourceType, UploadWork work) {
        try {
            if (!uploadTransitions.start(uploadId)) {
                return;
            }
            UploadResult result = work.run(() -> uploadQueryRepository.isActive(uploadId));
            // 닫히는 중이면 상태를 바꾸지 않는다. 남은 행은 다음 기동의 재시작 정리가 처리한다
            if (uploadQueue.isShuttingDown()) {
                return;
            }
            switch (result) {
                case UploadResult.Completed completed -> uploadTransitions.complete(uploadId, completed);
                case UploadResult.Failed failed -> uploadTransitions.fail(uploadId, failed.failureCode());
                case UploadResult.Stopped stopped -> {
                }
            }
        } catch (Throwable e) {
            // Error를 포함해 무엇이 나도 업로드가 진행 중으로 남지 않게 한다
            if (!uploadQueue.isShuttingDown()) {
                UploadFailureCode failureCode = failureCodeOf(e);
                if (failureCode == UploadFailureCode.PROCESSING_ERROR) {
                    // 메시지와 stack trace에는 파일 내용이 섞일 수 있어 클래스 이름만 남긴다
                    log.error("upload processing failed uploadId={} exception={}", uploadId,
                            e.getClass().getSimpleName());
                }
                failQuietly(uploadId, sourceType, failureCode);
            }
        }
    }

    private UploadFailureCode failureCodeOf(Throwable error) {
        return error instanceof ApplicationException e && e.getExceptionCode() == AiExceptionCode.AI_UNAVAILABLE
                ? UploadFailureCode.AI_UNAVAILABLE
                : UploadFailureCode.PROCESSING_ERROR;
    }

    private void failQuietly(Long uploadId, UploadSourceType sourceType, UploadFailureCode failureCode) {
        try {
            uploadTransitions.fail(uploadId, failureCode);
        } catch (Throwable e) {
            // 메시지와 stack trace에는 파일 내용이 섞일 수 있어 클래스 이름만 남긴다
            log.error("upload state change failed uploadId={} sourceType={} exception={}", uploadId, sourceType,
                    e.getClass().getSimpleName());
        }
    }
}
