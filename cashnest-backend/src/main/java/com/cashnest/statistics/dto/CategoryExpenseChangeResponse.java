package com.cashnest.statistics.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

/** GET /api/statistics/category-expense-changes의 응답. */
public record CategoryExpenseChangeResponse(
        @Schema(description = "조회한 월(yyyy-MM)", example = "2026-12")
        String yearMonth,

        @Schema(description = "전월(yyyy-MM)", example = "2026-11")
        String previousYearMonth,

        @Schema(description = "두 달 중 한 달이라도 지출이 있는 카테고리. |diff| 내림차순, 같으면 categoryId 오름차순")
        List<Item> items) {

    public CategoryExpenseChangeResponse {
        items = List.copyOf(items);
    }

    /** 카테고리별 전월 대비 지출 변화. */
    public record Item(
            @Schema(example = "1")
            long categoryId,

            @Schema(example = "식비")
            String categoryName,

            @Schema(example = "#F97316")
            String color,

            @Schema(example = "UTENSILS")
            String icon,

            @Schema(description = "이번 달 지출(원)", example = "12000")
            long currentAmount,

            @Schema(description = "전월 지출(원)", example = "10000")
            long previousAmount,

            @Schema(description = "currentAmount - previousAmount", example = "2000")
            long diff,

            @Schema(description = "증감률(%). 전월 0이면 null", example = "20.0", nullable = true)
            BigDecimal changeRate) {
    }
}
