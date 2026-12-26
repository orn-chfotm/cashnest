package com.cashnest.statistics.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

/** GET /api/statistics/category-expenses의 응답. */
public record CategoryExpenseResponse(
        @Schema(description = "조회한 월(yyyy-MM)", example = "2026-12")
        String yearMonth,

        @Schema(description = "월 지출 합계(원)", example = "1700000")
        long totalExpense,

        @Schema(description = "금액 0 초과 카테고리. 금액 내림차순, 같으면 categoryId 오름차순")
        List<Item> items) {

    public CategoryExpenseResponse {
        items = List.copyOf(items);
    }

    /** 카테고리별 지출. */
    public record Item(
            @Schema(example = "1")
            long categoryId,

            @Schema(example = "식비")
            String categoryName,

            @Schema(example = "#F97316")
            String color,

            @Schema(example = "UTENSILS")
            String icon,

            @Schema(description = "카테고리 지출 합계(원)", example = "12000")
            long amount,

            @Schema(description = "지출 비율(%). 소수 첫째 자리 반올림", example = "33.3")
            BigDecimal ratio) {
    }
}
