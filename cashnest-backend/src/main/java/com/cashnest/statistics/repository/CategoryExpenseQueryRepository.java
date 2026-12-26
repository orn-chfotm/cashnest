package com.cashnest.statistics.repository;

import com.cashnest.statistics.dto.CategoryExpenseRow;
import java.time.LocalDate;
import java.util.List;

public interface CategoryExpenseQueryRepository {

    /**
     * 사용자의 [from, to] 기간 지출을 카테고리별로 한 번에 집계한다.
     * boundary 이전 날짜는 previousAmount, boundary 이후 날짜는 currentAmount에 합산한다.
     * 기간에 지출이 있는 카테고리만 담으며 정렬은 보장하지 않는다.
     */
    List<CategoryExpenseRow> findCategoryExpenses(Long userId, LocalDate from, LocalDate boundary, LocalDate to);
}
