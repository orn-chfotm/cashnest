package com.cashnest.statistics.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** GET /api/statistics/monthly-trend의 응답. */
public record MonthlyTrendResponse(
        @Schema(description = "기준 월을 포함한 최근 months개월. 오래된 달부터, 빈 달은 0")
        List<MonthlyItem> items) {

    public MonthlyTrendResponse {
        items = List.copyOf(items);
    }

    /** 한 달의 수입·지출. */
    public record MonthlyItem(
            @Schema(example = "2026-12")
            String yearMonth,

            @Schema(description = "월 수입 합계(원)", example = "3000000")
            long income,

            @Schema(description = "월 지출 합계(원)", example = "1700000")
            long expense) {
    }
}
