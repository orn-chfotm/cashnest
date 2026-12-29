package com.cashnest.upload.domain;

import com.cashnest.category.domain.CategoryType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/** 등록 후보 한 건. result 컬럼의 JSON과 후보 조회 응답이 같은 모양이다. */
public record UploadCandidate(
        @Schema(description = "업로드 안에서 후보를 구별하는 번호(파일의 행·줄 번호, 사진은 1)", example = "7")
        int rowNumber,

        @Schema(description = "알 수 없으면 null", example = "EXPENSE")
        CategoryType type,

        @Schema(description = "거래일(yyyy-MM-dd). 알 수 없으면 null", example = "2026-12-01")
        LocalDate ledgerDate,

        @Schema(description = "금액(원). 알 수 없으면 null", example = "12000")
        Long amount,

        @Schema(description = "알 수 없거나 그 사이 삭제됐으면 null", example = "1")
        Long categoryId,

        @Schema(description = "AI가 고른 카테고리면 true", example = "true")
        boolean categoryRecommended,

        @Schema(description = "없으면 null", example = "행복식당")
        String memo,

        @Schema(description = "없으면 null", example = "카드")
        String paymentMethod,

        List<CandidateError> errors,

        @Schema(description = "표시할 중복이 없으면 null")
        CandidateDuplicate duplicate
) {
}
