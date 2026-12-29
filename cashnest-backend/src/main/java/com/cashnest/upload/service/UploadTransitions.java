package com.cashnest.upload.service;

import com.cashnest.ai.domain.AiFeature;
import com.cashnest.ai.service.AiUsageService;
import com.cashnest.ai.service.AiUsageTicket;
import com.cashnest.upload.domain.DuplicateCheck;
import com.cashnest.upload.domain.DuplicateStatus;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.domain.UploadFailureCode;
import com.cashnest.upload.domain.UploadSourceType;
import com.cashnest.upload.domain.UploadStatus;
import com.cashnest.upload.dto.UploadReadyValues;
import com.cashnest.upload.dto.UploadReservation;
import com.cashnest.upload.repository.UploadQueryRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * 업로드의 상태 변경(데이터 모델 §8 '상태 변경과 사용량'). 바뀐 행이 1개일 때만 true이고
 * 같은 트랜잭션에서 예약을 돌려준다.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class UploadTransitions {

    private static final Duration RETENTION = Duration.ofDays(7);

    private final UploadQueryRepository uploadQueryRepository;
    private final AiUsageService aiUsageService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    /** 처리 시작: QUEUED에서 PROCESSING으로. */
    public boolean start(Long uploadId) {
        return uploadQueryRepository.start(uploadId, clock.instant()) == 1;
    }

    /** 완성. 템플릿의 중복 확인 실패면 QUEUED에서도 바꾸고 예약을 돌려준다. */
    public boolean complete(Long uploadId, UploadResult.Completed result) {
        Optional<UploadReservation> reservation = uploadQueryRepository.findReservation(uploadId);
        if (reservation.isEmpty()) {
            return false;
        }
        boolean refund = reservation.get().sourceType() == UploadSourceType.TEMPLATE
                && result.duplicateCheck() == DuplicateCheck.FAILED;
        List<UploadStatus> from = refund
                ? List.of(UploadStatus.QUEUED, UploadStatus.PROCESSING)
                : List.of(UploadStatus.PROCESSING);
        if (uploadQueryRepository.complete(uploadId, from, readyValues(result)) != 1) {
            return false;
        }
        if (refund) {
            refund(reservation.get());
        }
        return true;
    }

    /** 처리 실패와 재시작 정리: 진행 중에서 FAILED로. */
    public boolean fail(Long uploadId, UploadFailureCode failureCode) {
        Optional<UploadReservation> reservation = uploadQueryRepository.findReservation(uploadId);
        Instant now = clock.instant();
        if (reservation.isEmpty()
                || uploadQueryRepository.fail(uploadId, failureCode, now, now.plus(RETENTION)) != 1) {
            return false;
        }
        refund(reservation.get());
        return true;
    }

    /** 사용자 취소: 진행 중인 내 업로드를 지운다. */
    public boolean cancel(Long userId, Long uploadId) {
        Optional<UploadReservation> reservation = uploadQueryRepository.findReservation(userId, uploadId);
        if (reservation.isEmpty() || uploadQueryRepository.deleteActive(userId, uploadId) != 1) {
            return false;
        }
        refund(reservation.get());
        return true;
    }

    /** 대기 자리가 차서 접수를 되돌린다: QUEUED 행을 지운다. */
    public boolean revert(Long uploadId) {
        Optional<UploadReservation> reservation = uploadQueryRepository.findReservation(uploadId);
        if (reservation.isEmpty() || uploadQueryRepository.deleteQueued(uploadId) != 1) {
            return false;
        }
        refund(reservation.get());
        return true;
    }

    private void refund(UploadReservation reservation) {
        if (reservation.usagePeriodStart() != null) {
            aiUsageService.cancelInCurrentTransaction(new AiUsageTicket(
                    reservation.userId(), AiFeature.UPLOAD_SCAN, reservation.usagePeriodStart()));
        }
    }

    private UploadReadyValues readyValues(UploadResult.Completed result) {
        List<UploadCandidate> candidates = result.candidates();
        int errors = (int) candidates.stream().filter(candidate -> !candidate.errors().isEmpty()).count();
        int duplicates = (int) candidates.stream()
                .filter(candidate -> candidate.duplicate() != null
                        && candidate.duplicate().status() == DuplicateStatus.SUSPECTED)
                .count();
        Instant now = clock.instant();
        return new UploadReadyValues(objectMapper.writeValueAsString(candidates), candidates.size(), errors,
                duplicates, result.duplicateCheck(), now, now.plus(RETENTION));
    }
}
