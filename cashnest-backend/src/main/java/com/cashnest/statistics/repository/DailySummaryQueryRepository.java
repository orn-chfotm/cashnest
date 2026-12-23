package com.cashnest.statistics.repository;

import com.cashnest.statistics.dto.DailySummaryResponse.DailyItem;
import java.time.LocalDate;
import java.util.List;

public interface DailySummaryQueryRepository {

    /** 사용자의 거래를 [from, to] 기간의 날짜별 수입·지출·거래 수로 집계해 날짜 오름차순으로 조회한다. 거래 없는 날은 없다. */
    List<DailyItem> findDailySummary(Long userId, LocalDate from, LocalDate to);
}
