package com.cashnest.statistics.repository;

import com.cashnest.statistics.dto.DailySummaryResponse.DailyItem;
import java.time.LocalDate;
import java.util.List;

public interface DailySummaryQueryRepository {

    /** Daily income, expense and count of the user's ledgers in [from, to], ordered by date. Days without ledgers are absent. */
    List<DailyItem> findDailySummary(Long userId, LocalDate from, LocalDate to);
}
