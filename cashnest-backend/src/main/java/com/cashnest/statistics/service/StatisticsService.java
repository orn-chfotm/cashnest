package com.cashnest.statistics.service;

import com.cashnest.statistics.dto.DailySummaryQuery;
import com.cashnest.statistics.dto.DailySummaryResponse;
import com.cashnest.statistics.dto.DailySummaryResponse.DailyItem;
import com.cashnest.statistics.dto.MonthlySummaryQuery;
import com.cashnest.statistics.dto.MonthlySummaryResponse;
import com.cashnest.statistics.dto.MonthlyTrendQuery;
import com.cashnest.statistics.dto.MonthlyTrendResponse;
import com.cashnest.statistics.repository.DailySummaryQueryRepository;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class StatisticsService {

    private final DailySummaryQueryRepository dailySummaryQueryRepository;
    private final Clock clock;

    /** 한 달의 일별 수입·지출·거래 수와 월 합계를 만든다. 월을 주지 않으면 이번 달이다. 거래가 없는 날은 담지 않는다. */
    public DailySummaryResponse dailySummary(Long userId, DailySummaryQuery query) {
        YearMonth month = query.yearMonth() == null ? YearMonth.now(clock) : YearMonth.parse(query.yearMonth());
        List<DailyItem> items = dailySummaryQueryRepository.findDailySummary(
                userId, month.atDay(1), month.atEndOfMonth());
        long income = items.stream().mapToLong(DailyItem::income).sum();
        long expense = items.stream().mapToLong(DailyItem::expense).sum();
        return new DailySummaryResponse(month.toString(), income, expense, items);
    }

    /** 최소 골격: 구현 단계에서 실제 집계로 바꾼다. */
    public MonthlySummaryResponse monthlySummary(Long userId, MonthlySummaryQuery query) {
        YearMonth month = query.yearMonth() == null ? YearMonth.now(clock) : YearMonth.parse(query.yearMonth());
        return new MonthlySummaryResponse(month.toString(), 0, 0, 0);
    }

    /** 최소 골격: 구현 단계에서 실제 집계로 바꾼다. */
    public MonthlyTrendResponse monthlyTrend(Long userId, MonthlyTrendQuery query) {
        return new MonthlyTrendResponse(List.of());
    }
}
