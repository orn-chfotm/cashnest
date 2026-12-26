package com.cashnest.statistics.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** GET /api/statistics/monthly-summary의 응답. */
public record MonthlySummaryResponse(
        @Schema(description = "조회한 월(yyyy-MM)", example = "2026-12")
        String yearMonth,

        @Schema(description = "월 수입 합계(원)", example = "3000000")
        long income,

        @Schema(description = "월 지출 합계(원)", example = "1700000")
        long expense,

        @Schema(description = "수입 - 지출(원). 음수일 수 있다.", example = "1300000")
        long balance) {
}
