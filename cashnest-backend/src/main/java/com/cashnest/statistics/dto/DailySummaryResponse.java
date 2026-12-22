package com.cashnest.statistics.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/** GET /api/statistics/daily-summary의 응답. */
public record DailySummaryResponse(
        @Schema(description = "조회한 월(yyyy-MM)", example = "2026-12")
        String yearMonth,

        @Schema(description = "월 수입 합계(원)", example = "3000000")
        long income,

        @Schema(description = "월 지출 합계(원)", example = "1700000")
        long expense,

        @Schema(description = "거래가 1건 이상 있는 날만 날짜 오름차순으로 담는다. 거래 없는 날은 없다.")
        List<DailyItem> items) {

    public DailySummaryResponse {
        items = List.copyOf(items);
    }

    /** 하루의 수입·지출·거래 수. */
    public record DailyItem(
            @Schema(example = "2026-12-01")
            LocalDate date,

            @Schema(description = "그날 수입 합계(원)", example = "0")
            long income,

            @Schema(description = "그날 지출 합계(원)", example = "12000")
            long expense,

            @Schema(description = "그날 거래 수", example = "1")
            long count) {
    }
}
