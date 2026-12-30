package com.cashnest.upload.domain;

import com.cashnest.category.domain.CategoryType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/** 후보와 비슷한 거래 한 건. */
public record DuplicateMatch(
        @Schema(description = "LEDGER는 내 기존 거래, FILE은 같은 파일의 앞선 행", example = "LEDGER")
        DuplicateSource source,

        @Schema(description = "FILE일 때만 값이 있다.")
        Integer rowNumber,

        @Schema(example = "2026-12-01")
        LocalDate ledgerDate,

        @Schema(description = "FILE 상대의 유형을 모르면 null", example = "EXPENSE")
        CategoryType type,

        @Schema(description = "금액(원)", example = "12000")
        long amount,

        @Schema(description = "없으면 null", example = "행복식당 점심")
        String memo,

        @Schema(description = "없으면 null", example = "식비")
        String categoryName
) {
}
