package com.cashnest.upload.domain;

import com.cashnest.category.domain.CategoryType;
import java.time.LocalDate;
import java.util.List;

/** 등록 후보 한 건. result 컬럼의 JSON과 후보 조회 응답이 같은 모양이다. */
public record UploadCandidate(int rowNumber, CategoryType type, LocalDate ledgerDate, Long amount, Long categoryId,
        boolean categoryRecommended, String memo, String paymentMethod, List<CandidateError> errors,
        CandidateDuplicate duplicate) {
}
