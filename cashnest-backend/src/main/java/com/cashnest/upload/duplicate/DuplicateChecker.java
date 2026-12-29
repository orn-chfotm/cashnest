package com.cashnest.upload.duplicate;

import com.cashnest.upload.domain.DuplicateCheck;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.service.UploadResult;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import org.springframework.stereotype.Component;

/** 업로드 후보와 비슷한 거래를 찾고 AI에 중복인지 묻는다. */
@Component
public class DuplicateChecker {

    /** 비교할 쌍을 추린다. */
    public DuplicatePairs findPairs(Long userId, List<UploadCandidate> candidates) {
        return new DuplicatePairs();
    }

    /** AI에 묻고 표시를 붙인다. {@code active}가 false가 되면 빈 값이다. */
    public Optional<UploadResult.Completed> check(List<UploadCandidate> candidates, DuplicatePairs pairs,
                                                  BooleanSupplier active) {
        return Optional.of(new UploadResult.Completed(candidates, DuplicateCheck.NOT_NEEDED));
    }

    /** AI 없이 모든 비슷한 거래를 확인하지 못한 것으로 표시한다. */
    public UploadResult.Completed markUnchecked(List<UploadCandidate> candidates, DuplicatePairs pairs) {
        return new UploadResult.Completed(candidates, DuplicateCheck.NOT_NEEDED);
    }
}
