package com.cashnest.statistics.dto;

import jakarta.validation.constraints.Pattern;

/** Query of daily-summary. {@code yearMonth} is optional (default: this month), 2000-01 to 2099-12. */
public record DailySummaryQuery(
        @Pattern(regexp = "^20\\d{2}-(0[1-9]|1[0-2])$", message = "형식이 올바르지 않습니다.") String yearMonth) {
}
