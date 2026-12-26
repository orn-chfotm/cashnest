package com.cashnest.statistics.service;

import com.cashnest.statistics.dto.CategoryExpenseChangeQuery;
import com.cashnest.statistics.dto.CategoryExpenseChangeResponse;
import com.cashnest.statistics.dto.CategoryExpenseQuery;
import com.cashnest.statistics.dto.CategoryExpenseResponse;
import com.cashnest.statistics.dto.CategoryExpenseRow;
import com.cashnest.statistics.repository.CategoryExpenseQueryRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 카테고리별 지출 통계. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CategoryStatisticsService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final CategoryExpenseQueryRepository categoryExpenseQueryRepository;
    private final Clock clock;

    /** 한 달의 카테고리별 지출 금액과 비율을 만든다. 금액 내림차순, 같으면 categoryId 오름차순이다. */
    public CategoryExpenseResponse categoryExpenses(Long userId, CategoryExpenseQuery query) {
        YearMonth month = resolve(query.yearMonth());
        List<CategoryExpenseRow> rows = categoryExpenseQueryRepository.findCategoryExpenses(
                userId, month.atDay(1), month.atDay(1), month.atEndOfMonth());
        List<CategoryExpenseRow> spent = rows.stream().filter(row -> row.currentAmount() > 0)
                .sorted(Comparator.comparingLong(CategoryExpenseRow::currentAmount).reversed()
                        .thenComparingLong(CategoryExpenseRow::categoryId))
                .toList();
        long total = spent.stream().mapToLong(CategoryExpenseRow::currentAmount).sum();
        List<CategoryExpenseResponse.Item> items = spent.stream()
                .map(row -> new CategoryExpenseResponse.Item(row.categoryId(), row.categoryName(), row.color(),
                        row.icon().name(), row.currentAmount(), percent(row.currentAmount(), total)))
                .toList();
        return new CategoryExpenseResponse(month.toString(), total, items);
    }

    /** 한 달과 전월의 카테고리별 지출 차이와 증감률을 만든다. |diff| 내림차순, 같으면 categoryId 오름차순이다. */
    public CategoryExpenseChangeResponse categoryExpenseChanges(Long userId, CategoryExpenseChangeQuery query) {
        YearMonth month = resolve(query.yearMonth());
        YearMonth previousMonth = month.minusMonths(1);
        List<CategoryExpenseRow> rows = categoryExpenseQueryRepository.findCategoryExpenses(
                userId, previousMonth.atDay(1), month.atDay(1), month.atEndOfMonth());
        List<CategoryExpenseChangeResponse.Item> items = rows.stream()
                .filter(row -> row.currentAmount() > 0 || row.previousAmount() > 0)
                .sorted(Comparator.comparingLong((CategoryExpenseRow row) ->
                                Math.abs(row.currentAmount() - row.previousAmount())).reversed()
                        .thenComparingLong(CategoryExpenseRow::categoryId))
                .map(row -> toChangeItem(row))
                .toList();
        return new CategoryExpenseChangeResponse(month.toString(), previousMonth.toString(), items);
    }

    private YearMonth resolve(String yearMonth) {
        return yearMonth == null ? YearMonth.now(clock) : YearMonth.parse(yearMonth);
    }

    private CategoryExpenseChangeResponse.Item toChangeItem(CategoryExpenseRow row) {
        long diff = row.currentAmount() - row.previousAmount();
        BigDecimal changeRate = row.previousAmount() == 0 ? null : percent(diff, row.previousAmount());
        return new CategoryExpenseChangeResponse.Item(row.categoryId(), row.categoryName(), row.color(),
                row.icon().name(), row.currentAmount(), row.previousAmount(), diff, changeRate);
    }

    /** part / whole을 백분율로 바꿔 소수 첫째 자리까지 반올림(HALF_UP)한다. */
    private BigDecimal percent(long part, long whole) {
        return BigDecimal.valueOf(part).multiply(HUNDRED)
                .divide(BigDecimal.valueOf(whole), 1, RoundingMode.HALF_UP);
    }
}
