package com.cashnest.upload.service;

import com.cashnest.ai.code.AiExceptionCode;
import com.cashnest.ai.domain.AiFeature;
import com.cashnest.ai.service.AiUsageService;
import com.cashnest.ai.service.AiUsageTicket;
import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.upload.code.UploadExceptionCode;
import com.cashnest.upload.domain.Upload;
import com.cashnest.upload.dto.UploadResponse;
import com.cashnest.upload.repository.UploadQueryRepository;
import com.cashnest.upload.repository.UploadRepository;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** 업로드 접수(데이터 모델 §8 '접수'). */
@Service
@RequiredArgsConstructor
public class UploadIntakeService {

    private static final Logger log = LoggerFactory.getLogger(UploadIntakeService.class);
    private static final String ACTIVE_UNIQUE = "uk_uploads_user_id_active";
    private static final int REVIEW_LIMIT = 10;
    private static final int FILE_NAME_LENGTH = 255;

    private final UploadRepository uploadRepository;
    private final UploadQueryRepository uploadQueryRepository;
    private final UploadTransitions uploadTransitions;
    private final UploadProcessor uploadProcessor;
    private final AiUsageService aiUsageService;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    /**
     * 파일을 다 읽은 업로드를 접수한다. AI가 필요하면 1회를 예약하고 뒤 처리를 실행기에 넘긴 뒤 바로 돌려준다.
     * AI가 필요 없으면 READY로 저장한다. {@code readyResult}가 있는 업로드는 한도 초과나 자리 부족에서 거절하지 않고
     * 그 결과로 READY가 된다. 파일 이름은 경로와 제어 문자를 빼고 앞 255자만 저장한다.
     * 트랜잭션 밖에서 불러야 한다.
     *
     * @throws ApplicationException {@code UPLOAD_IN_PROGRESS}: 순서 대기나 처리 중인 업로드가 있을 때(동시 접수 포함),
     *         {@code UPLOAD_REVIEW_LIMIT_EXCEEDED}: 확인 대기가 10건일 때,
     *         {@code AI_USAGE_LIMIT_EXCEEDED}: 이번 기간 한도에 닿았을 때,
     *         {@code UPLOAD_QUEUE_FULL}: 대기 자리가 찼을 때
     */
    public UploadResponse accept(Long userId, UploadDraft draft) {
        // 예약하기 전에 거절할 수 있는 것을 먼저 확인한다
        if (uploadQueryRepository.existsActive(userId)) {
            throw new ApplicationException(UploadExceptionCode.UPLOAD_IN_PROGRESS);
        }
        checkReviewLimit(userId);

        UploadWork work = draft.work();
        AiUsageTicket ticket = null;
        if (work != null) {
            try {
                ticket = aiUsageService.consume(userId, AiFeature.UPLOAD_SCAN);
            } catch (ApplicationException e) {
                if (e.getExceptionCode() != AiExceptionCode.AI_USAGE_LIMIT_EXCEEDED || draft.readyResult() == null) {
                    throw e;
                }
                work = null;
            }
        }

        UploadResponse response = insert(userId, draft, ticket, work == null);
        if (work == null || uploadProcessor.submit(response.id(), draft.sourceType(), work)) {
            return response;
        }
        if (draft.readyResult() == null) {
            uploadTransitions.revert(response.id());
            throw new ApplicationException(UploadExceptionCode.UPLOAD_QUEUE_FULL);
        }
        uploadTransitions.complete(response.id(), draft.readyResult());
        return uploadQueryRepository.findSummary(userId, response.id(), clock.instant()).orElse(response);
    }

    // 행을 넣지 못하면 예약한 1회를 돌려준다
    private UploadResponse insert(Long userId, UploadDraft draft, AiUsageTicket ticket, boolean readyNow) {
        boolean inserted = false;
        try {
            UploadResponse response = transactionTemplate.execute(status -> {
                Upload upload = uploadRepository.saveAndFlush(Upload.queued(userId, draft.sourceType(),
                        sanitize(draft.fileName()), ticket == null ? null : ticket.periodStart()));
                // 같은 회원의 동시 접수는 위 INSERT의 유일 인덱스에서 차례를 기다리므로 여기서 다시 세면 넘지 않는다
                checkReviewLimit(userId);
                if (readyNow) {
                    uploadTransitions.start(upload.getId());
                    uploadTransitions.complete(upload.getId(), draft.readyResult());
                }
                return uploadQueryRepository.findSummary(userId, upload.getId(), clock.instant()).orElseThrow();
            });
            inserted = true;
            return response;
        } catch (DataIntegrityViolationException e) {
            if (isViolationOfActiveUnique(e)) {
                throw new ApplicationException(UploadExceptionCode.UPLOAD_IN_PROGRESS);
            }
            throw e;
        } finally {
            if (!inserted && ticket != null) {
                cancelQuietly(ticket);
            }
        }
    }

    private void checkReviewLimit(Long userId) {
        if (uploadQueryRepository.countReady(userId, clock.instant()) >= REVIEW_LIMIT) {
            throw new ApplicationException(UploadExceptionCode.UPLOAD_REVIEW_LIMIT_EXCEEDED);
        }
    }

    private void cancelQuietly(AiUsageTicket ticket) {
        try {
            aiUsageService.cancel(ticket);
        } catch (RuntimeException e) {
            // 원래 오류를 덮지 않는다
            log.error("upload usage cancel failed exception={}", e.getClass().getSimpleName());
        }
    }

    private String sanitize(String fileName) {
        String name = fileName.substring(Math.max(fileName.lastIndexOf('/'), fileName.lastIndexOf('\\')) + 1);
        StringBuilder cleaned = new StringBuilder();
        name.codePoints()
                .filter(codePoint -> !Character.isISOControl(codePoint))
                .limit(FILE_NAME_LENGTH)
                .forEach(cleaned::appendCodePoint);
        return cleaned.toString();
    }

    private boolean isViolationOfActiveUnique(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve
                    && ACTIVE_UNIQUE.equalsIgnoreCase(cve.getConstraintName())) {
                return true;
            }
        }
        return false;
    }
}
