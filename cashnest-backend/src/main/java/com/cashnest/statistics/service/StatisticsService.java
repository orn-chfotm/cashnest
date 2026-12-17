package com.cashnest.statistics.service;

import com.cashnest.statistics.dto.DailySummaryQuery;
import com.cashnest.statistics.dto.DailySummaryResponse;
import com.cashnest.statistics.dto.DailySummaryResponse.DailyItem;
import com.cashnest.statistics.repository.DailySummaryQueryRepository;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StatisticsService {

    private final DailySummaryQueryRepository dailySummaryQueryRepository;
    private final Clock clock;

    public StatisticsService(DailySummaryQueryRepository dailySummaryQueryRepository, Clock clock) {
        this.dailySummaryQueryRepository = dailySummaryQueryRepository;
        this.clock = clock;
    }

    public DailySummaryResponse dailySummary(Long userId, DailySummaryQuery query) {
        YearMonth month = query.yearMonth() == null ? YearMonth.now(clock) : YearMonth.parse(query.yearMonth());
        List<DailyItem> items = dailySummaryQueryRepository.findDailySummary(
                userId, month.atDay(1), month.atEndOfMonth());
        long income = items.stream().mapToLong(DailyItem::income).sum();
        long expense = items.stream().mapToLong(DailyItem::expense).sum();
        return new DailySummaryResponse(month.toString(), income, expense, items);
    }
}
