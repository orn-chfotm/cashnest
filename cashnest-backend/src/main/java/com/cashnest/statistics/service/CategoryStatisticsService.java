package com.cashnest.statistics.service;

import com.cashnest.statistics.dto.CategoryExpenseChangeQuery;
import com.cashnest.statistics.dto.CategoryExpenseChangeResponse;
import com.cashnest.statistics.dto.CategoryExpenseQuery;
import com.cashnest.statistics.dto.CategoryExpenseResponse;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 카테고리별 지출 통계. (test 단계 최소 골격: 집계 없이 빈 응답을 돌려준다) */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CategoryStatisticsService {

    private final Clock clock;

    /** 카테고리별 지출을 만든다. */
    public CategoryExpenseResponse categoryExpenses(Long userId, CategoryExpenseQuery query) {
        YearMonth month = query.yearMonth() == null ? YearMonth.now(clock) : YearMonth.parse(query.yearMonth());
        return new CategoryExpenseResponse(month.toString(), 0, List.of());
    }

    /** 카테고리별 전월 대비 지출 변화를 만든다. */
    public CategoryExpenseChangeResponse categoryExpenseChanges(Long userId, CategoryExpenseChangeQuery query) {
        YearMonth month = query.yearMonth() == null ? YearMonth.now(clock) : YearMonth.parse(query.yearMonth());
        return new CategoryExpenseChangeResponse(month.toString(), month.minusMonths(1).toString(), List.of());
    }
}
