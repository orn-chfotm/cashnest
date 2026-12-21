package com.cashnest.ledger.repository;

import static com.cashnest.category.domain.QCategory.category;
import static com.cashnest.ledger.domain.QLedger.ledger;
import static com.cashnest.ledger.domain.QLedgerTag.ledgerTag;
import static com.cashnest.ledger.domain.QTag.tag;

import com.cashnest.category.domain.Category;
import com.cashnest.ledger.domain.Ledger;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class LedgerQueryRepositoryImpl implements LedgerQueryRepository {

    private final JPAQueryFactory queryFactory;

    public LedgerQueryRepositoryImpl(JPAQueryFactory queryFactory) {
        this.queryFactory = queryFactory;
    }

    @Override
    public Optional<Ledger> findOwnedWithDetails(Long userId, Long id) {
        return Optional.ofNullable(queryFactory
                .selectFrom(ledger)
                .join(ledger.category, category).fetchJoin()
                .leftJoin(ledger.tagLinks, ledgerTag).fetchJoin()
                .leftJoin(ledgerTag.tag, tag).fetchJoin()
                .where(ledger.id.eq(id), ledger.userId.eq(userId))
                .fetchOne());
    }

    @Override
    public long countByCategory(Long userId, Long categoryId) {
        Long count = queryFactory
                .select(ledger.count())
                .from(ledger)
                .where(ledger.userId.eq(userId), ledger.category.id.eq(categoryId))
                .fetchOne();
        return count == null ? 0 : count;
    }

    @Override
    public long moveToCategory(Long userId, Long fromCategoryId, Category toCategory) {
        return queryFactory
                .update(ledger)
                .set(ledger.category, toCategory)
                .set(ledger.updatedAt, Instant.now())
                .where(ledger.userId.eq(userId), ledger.category.id.eq(fromCategoryId))
                .execute();
    }

    @Override
    public long deleteTagLinksByCategory(Long userId, Long categoryId) {
        return queryFactory
                .delete(ledgerTag)
                .where(ledgerTag.ledger.id.in(JPAExpressions
                        .select(ledger.id)
                        .from(ledger)
                        .where(ledger.userId.eq(userId), ledger.category.id.eq(categoryId))))
                .execute();
    }

    @Override
    public long deleteByCategory(Long userId, Long categoryId) {
        return queryFactory
                .delete(ledger)
                .where(ledger.userId.eq(userId), ledger.category.id.eq(categoryId))
                .execute();
    }
}
