package com.cashnest.statistics.repository;

import static com.cashnest.ledger.domain.QLedger.ledger;

import com.cashnest.category.domain.CategoryType;
import com.cashnest.statistics.dto.DailySummaryResponse.DailyItem;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
public class DailySummaryQueryRepositoryImpl implements DailySummaryQueryRepository {

    private final JPAQueryFactory queryFactory;

    public DailySummaryQueryRepositoryImpl(JPAQueryFactory queryFactory) {
        this.queryFactory = queryFactory;
    }

    @Override
    public List<DailyItem> findDailySummary(Long userId, LocalDate from, LocalDate to) {
        NumberExpression<Long> income = sumOf(CategoryType.INCOME);
        NumberExpression<Long> expense = sumOf(CategoryType.EXPENSE);
        return queryFactory
                .select(Projections.constructor(DailyItem.class,
                        ledger.ledgerDate, income, expense, ledger.count()))
                .from(ledger)
                .where(ledger.userId.eq(userId), ledger.ledgerDate.between(from, to))
                .groupBy(ledger.ledgerDate)
                .orderBy(ledger.ledgerDate.asc())
                .fetch();
    }

    private NumberExpression<Long> sumOf(CategoryType type) {
        NumberExpression<Long> amountOfType = new CaseBuilder()
                .when(ledger.type.eq(type)).then(ledger.amount)
                .otherwise(0L);
        return amountOfType.sumLong().coalesce(0L);
    }
}
