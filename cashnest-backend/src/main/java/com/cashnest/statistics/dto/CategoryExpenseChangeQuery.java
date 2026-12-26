package com.cashnest.statistics.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;

/** GET /api/statistics/category-expense-changes의 조회 조건. 주지 않은 값은 null이다. */
public record CategoryExpenseChangeQuery(
        @Schema(description = "조회할 월(yyyy-MM). 없으면 이번 달", example = "2026-12")
        @Pattern(regexp = "^20\\d{2}-(0[1-9]|1[0-2])$", message = "형식이 올바르지 않습니다.") String yearMonth) {
}
