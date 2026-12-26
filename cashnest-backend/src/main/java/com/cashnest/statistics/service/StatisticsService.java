package com.cashnest.statistics.service;

import com.cashnest.statistics.dto.DailySummaryQuery;
import com.cashnest.statistics.dto.DailySummaryResponse;
import com.cashnest.statistics.dto.DailySummaryResponse.DailyItem;
import com.cashnest.statistics.dto.MonthlySummaryQuery;
import com.cashnest.statistics.dto.MonthlySummaryResponse;
import com.cashnest.statistics.dto.MonthlyTrendQuery;
import com.cashnest.statistics.dto.MonthlyTrendResponse;
import com.cashnest.statistics.dto.MonthlyTrendResponse.MonthlyItem;
import com.cashnest.statistics.repository.DailySummaryQueryRepository;
import java.time.Clock;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class StatisticsService {

    private final DailySummaryQueryRepository dailySummaryQueryRepository;
    private static final int DEFAULT_TREND_MONTHS = 6;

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

    /** 한 달의 수입·지출 합계와 잔액(수입 - 지출)을 만든다. 월을 주지 않으면 이번 달이다. */
    public MonthlySummaryResponse monthlySummary(Long userId, MonthlySummaryQuery query) {
        YearMonth month = query.yearMonth() == null ? YearMonth.now(clock) : YearMonth.parse(query.yearMonth());
        MonthlyItem total = sumByMonth(userId, month, month).get(month);
        return new MonthlySummaryResponse(month.toString(), total.income(), total.expense(),
                total.income() - total.expense());
    }

    /** 기준 월을 포함한 최근 months개월의 월별 수입·지출을 오래된 달부터 만든다. 빈 달은 0이다. */
    public MonthlyTrendResponse monthlyTrend(Long userId, MonthlyTrendQuery query) {
        YearMonth end = query.yearMonth() == null ? YearMonth.now(clock) : YearMonth.parse(query.yearMonth());
        int months = query.months() == null ? DEFAULT_TREND_MONTHS : query.months();
        YearMonth start = end.minusMonths(months - 1L);
        return new MonthlyTrendResponse(List.copyOf(sumByMonth(userId, start, end).values()));
    }

    /** [start, end] 달 전체를 한 번 조회해 달별로 합산한다. 거래 없는 달은 0으로 채우고 오래된 달부터 순서를 유지한다. */
    private Map<YearMonth, MonthlyItem> sumByMonth(Long userId, YearMonth start, YearMonth end) {
        Map<YearMonth, long[]> sums = new LinkedHashMap<>();
        for (YearMonth m = start; !m.isAfter(end); m = m.plusMonths(1)) {
            sums.put(m, new long[2]);
        }
        for (DailyItem item : dailySummaryQueryRepository.findDailySummary(
                userId, start.atDay(1), end.atEndOfMonth())) {
            long[] sum = sums.get(YearMonth.from(item.date()));
            sum[0] += item.income();
            sum[1] += item.expense();
        }
        Map<YearMonth, MonthlyItem> result = new LinkedHashMap<>();
        sums.forEach((m, sum) -> result.put(m, new MonthlyItem(m.toString(), sum[0], sum[1])));
        return result;
    }
}
