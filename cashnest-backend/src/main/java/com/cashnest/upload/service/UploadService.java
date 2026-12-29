package com.cashnest.upload.service;

import com.cashnest.category.domain.Category;
import com.cashnest.category.domain.CategoryType;
import com.cashnest.category.repository.CategoryQueryRepository;
import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.upload.code.UploadExceptionCode;
import com.cashnest.upload.domain.Upload;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.domain.UploadStatus;
import com.cashnest.upload.dto.UploadDetailResponse;
import com.cashnest.upload.dto.UploadResponse;
import com.cashnest.upload.repository.UploadQueryRepository;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/** 접수한 업로드의 목록, 후보 조회, 취소, 버리기. 보관 기간이 지난 업로드는 없는 것으로 본다. */
@Service
@RequiredArgsConstructor
public class UploadService {

    private final UploadQueryRepository uploadQueryRepository;
    private final CategoryQueryRepository categoryQueryRepository;
    private final UploadTransitions uploadTransitions;
    private final UploadQueue uploadQueue;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    /** 내 업로드 목록을 만든 시각, id 내림차순으로 돌려준다. 후보는 읽지 않는다. */
    public List<UploadResponse> list(Long userId) {
        return uploadQueryRepository.findSummaries(userId, clock.instant());
    }

    /**
     * 확인 대기인 업로드의 후보를 돌려준다. 카테고리가 지금 내 카테고리에 없거나 유형이 다른 후보는
     * {@code categoryId}를 null, {@code categoryRecommended}를 false로 바꾼다.
     *
     * @throws ApplicationException {@code UPLOAD_NOT_FOUND}: 없거나, 다른 사용자의 것이거나, 보관 기간이 지났을 때,
     *         {@code UPLOAD_NOT_READY}: READY가 아닐 때
     */
    @Transactional(readOnly = true)
    public UploadDetailResponse get(Long userId, Long uploadId) {
        Upload upload = uploadQueryRepository.findVisible(userId, uploadId, clock.instant())
                .orElseThrow(() -> new ApplicationException(UploadExceptionCode.UPLOAD_NOT_FOUND));
        if (upload.getStatus() != UploadStatus.READY) {
            throw new ApplicationException(UploadExceptionCode.UPLOAD_NOT_READY);
        }
        List<UploadCandidate> candidates = objectMapper.readValue(upload.getResult(), new TypeReference<>() {
        });
        // 후보마다 조회하지 않도록 내 카테고리를 한 번에 읽는다
        Map<Long, CategoryType> myCategories = categoryQueryRepository.findAllOrdered(userId, null).stream()
                .collect(Collectors.toMap(Category::getId, Category::getType));
        return new UploadDetailResponse(UploadResponse.from(upload),
                candidates.stream().map(candidate -> recheckCategory(candidate, myCategories)).toList());
    }

    /**
     * 순서 대기나 처리 중인 업로드를 지우고 예약한 1회를 돌려준다.
     *
     * @throws ApplicationException {@code UPLOAD_NOT_FOUND}: 없거나, 다른 사용자의 것이거나, 보관 기간이 지났을 때,
     *         {@code UPLOAD_ALREADY_FINISHED}: 이미 READY나 FAILED일 때
     */
    public void cancel(Long userId, Long uploadId) {
        // 상태 변경이 커밋된 뒤 대기 목록에서 빼야 하므로 이 메서드에는 트랜잭션이 없다
        if (uploadTransitions.cancel(userId, uploadId)) {
            uploadQueue.remove(uploadId);
            return;
        }
        throw rejected(userId, uploadId, UploadExceptionCode.UPLOAD_ALREADY_FINISHED);
    }

    /**
     * 확인 대기나 실패한 업로드를 지운다. 사용량은 바뀌지 않는다.
     *
     * @throws ApplicationException {@code UPLOAD_NOT_FOUND}: 없거나, 다른 사용자의 것이거나, 보관 기간이 지났을 때,
     *         {@code UPLOAD_IN_PROGRESS}: 순서 대기나 처리 중일 때
     */
    @Transactional
    public void discard(Long userId, Long uploadId) {
        if (uploadQueryRepository.deleteFinished(userId, uploadId, clock.instant()) != 1) {
            throw rejected(userId, uploadId, UploadExceptionCode.UPLOAD_IN_PROGRESS);
        }
    }

    // 조건부 변경이 0행일 때 이유를 가른다
    private ApplicationException rejected(Long userId, Long uploadId, UploadExceptionCode otherwise) {
        return new ApplicationException(uploadQueryRepository.findStatus(userId, uploadId, clock.instant())
                .isPresent() ? otherwise : UploadExceptionCode.UPLOAD_NOT_FOUND);
    }

    private UploadCandidate recheckCategory(UploadCandidate candidate, Map<Long, CategoryType> myCategories) {
        Long categoryId = candidate.categoryId();
        if (categoryId == null
                || (myCategories.containsKey(categoryId) && myCategories.get(categoryId) == candidate.type())) {
            return candidate;
        }
        return new UploadCandidate(candidate.rowNumber(), candidate.type(), candidate.ledgerDate(),
                candidate.amount(), null, false, candidate.memo(), candidate.paymentMethod(), candidate.errors(),
                candidate.duplicate());
    }
}
