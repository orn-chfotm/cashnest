package com.cashnest.statistics.repository;

import static com.cashnest.category.domain.QCategory.category;
import static com.cashnest.ledger.domain.QLedger.ledger;

import com.cashnest.category.domain.CategoryType;
import com.cashnest.statistics.dto.CategoryExpenseRow;
import com.cashnest.statistics.dto.QCategoryExpenseRow;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CategoryExpenseQueryRepositoryImpl implements CategoryExpenseQueryRepository {

    private final JPAQueryFactory queryFactory;

    @Override
    public List<CategoryExpenseRow> findCategoryExpenses(
            Long userId, LocalDate from, LocalDate boundary, LocalDate to) {
        NumberExpression<Long> current = sumWhen(ledger.ledgerDate.goe(boundary));
        NumberExpression<Long> previous = sumWhen(ledger.ledgerDate.lt(boundary));
        return queryFactory
                .select(new QCategoryExpenseRow(
                        category.id, category.name, category.color, category.icon, current, previous))
                .from(ledger)
                .join(ledger.category, category).on(category.userId.eq(ledger.userId))
                .where(ledger.userId.eq(userId),
                        ledger.type.eq(CategoryType.EXPENSE),
                        ledger.ledgerDate.between(from, to))
                .groupBy(category.id, category.name, category.color, category.icon)
                .fetch();
    }

    private NumberExpression<Long> sumWhen(BooleanExpression condition) {
        return new CaseBuilder().when(condition).then(ledger.amount).otherwise(0L).sumLong().coalesce(0L);
    }
}
