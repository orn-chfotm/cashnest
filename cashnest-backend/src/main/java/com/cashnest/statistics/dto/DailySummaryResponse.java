package com.cashnest.statistics.dto;

import java.time.LocalDate;
import java.util.List;

public record DailySummaryResponse(String yearMonth, long income, long expense, List<DailyItem> items) {

    public DailySummaryResponse {
        items = List.copyOf(items);
    }

    public record DailyItem(LocalDate date, long income, long expense, long count) {
    }
}
