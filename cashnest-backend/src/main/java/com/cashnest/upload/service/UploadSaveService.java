package com.cashnest.upload.service;

import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.ledger.service.LedgerService;
import com.cashnest.upload.code.UploadExceptionCode;
import com.cashnest.upload.dto.UploadSaveRequest;
import com.cashnest.upload.dto.UploadSaveResponse;
import com.cashnest.upload.repository.UploadQueryRepository;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 확인을 마친 업로드를 거래로 저장한다. */
@Service
@RequiredArgsConstructor
public class UploadSaveService {

    private final UploadQueryRepository uploadQueryRepository;
    private final LedgerService ledgerService;
    private final Clock clock;

    /**
     * 요청의 거래를 모두 저장하고 업로드를 지운다. 둘은 함께 성공하거나 함께 실패한다.
     *
     * @throws ApplicationException {@code UPLOAD_NOT_FOUND}: 없거나, 다른 사용자의 것이거나, 보관 기간이 지났을 때,
     *         {@code UPLOAD_NOT_READY}: READY가 아닐 때, {@code CATEGORY_NOT_FOUND}: 카테고리가 없거나 다른 사용자의
     *         카테고리일 때(처리 중 삭제 포함), {@code LEDGER_CATEGORY_TYPE_MISMATCH}: 거래 유형과 카테고리 유형이 다를 때
     */
    @Transactional
    public UploadSaveResponse save(Long userId, Long uploadId, UploadSaveRequest request) {
        Instant now = clock.instant();
        // 업로드를 먼저 지워 행을 잠근다. 동시에 온 저장·버리기는 여기서 기다렸다가 0행이 된다. 뒤에서 실패하면 삭제도 되돌려진다
        if (uploadQueryRepository.deleteReady(userId, uploadId, now) != 1) {
            throw new ApplicationException(uploadQueryRepository.findStatus(userId, uploadId, now).isPresent()
                    ? UploadExceptionCode.UPLOAD_NOT_READY
                    : UploadExceptionCode.UPLOAD_NOT_FOUND);
        }
        return new UploadSaveResponse(ledgerService.createAll(userId, request.items()));
    }
}
