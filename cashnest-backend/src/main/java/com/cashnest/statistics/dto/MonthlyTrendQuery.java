package com.cashnest.statistics.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

/** GET /api/statistics/monthly-trend의 조회 조건. 주지 않은 값은 null이다. */
public record MonthlyTrendQuery(
        @Schema(description = "기준 월(yyyy-MM). 없으면 이번 달", example = "2026-12")
        @Pattern(regexp = "^20\\d{2}-(0[1-9]|1[0-2])$", message = "형식이 올바르지 않습니다.") String yearMonth,

        @Schema(description = "조회 개월 수(6~12). 없으면 6", example = "6")
        @Min(value = 6, message = "조회 기간은 {value}개월 이상이어야 합니다.")
        @Max(value = 12, message = "조회 기간은 {value}개월 이하여야 합니다.") Integer months) {
}
