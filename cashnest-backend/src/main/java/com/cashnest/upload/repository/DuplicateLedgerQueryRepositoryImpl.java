package com.cashnest.upload.repository;

import static com.cashnest.category.domain.QCategory.category;
import static com.cashnest.ledger.domain.QLedger.ledger;

import com.querydsl.core.types.Projections;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DuplicateLedgerQueryRepositoryImpl implements DuplicateLedgerQueryRepository {

    private final JPAQueryFactory queryFactory;

    @Override
    public List<LedgerRow> findComparable(Long userId, Collection<Long> amounts, LocalDate from, LocalDate to) {
        return queryFactory
                .select(Projections.constructor(LedgerRow.class,
                        ledger.id,
                        ledger.type,
                        ledger.ledgerDate,
                        ledger.amount,
                        ledger.memo,
                        category.name,
                        ledger.paymentMethod))
                .from(ledger)
                .join(ledger.category, category)
                .where(ledger.userId.eq(userId), ledger.amount.in(amounts), ledger.ledgerDate.between(from, to))
                .orderBy(ledger.id.asc())
                .fetch();
    }
}
