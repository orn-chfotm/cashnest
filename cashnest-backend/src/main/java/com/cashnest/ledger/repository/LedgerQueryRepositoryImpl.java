package com.cashnest.ledger.repository;

import static com.cashnest.category.domain.QCategory.category;
import static com.cashnest.ledger.domain.QLedger.ledger;
import static com.cashnest.ledger.domain.QLedgerTag.ledgerTag;
import static com.cashnest.ledger.domain.QTag.tag;

import com.cashnest.category.domain.Category;
import com.cashnest.ledger.domain.Ledger;
import com.cashnest.ledger.dto.LedgerSearchCondition;
import com.querydsl.core.BooleanBuilder;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.dsl.ComparableExpressionBase;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class LedgerQueryRepositoryImpl implements LedgerQueryRepository {

    private final JPAQueryFactory queryFactory;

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

    @Override
    public Page<Ledger> search(Long userId, LedgerSearchCondition condition, Pageable pageable) {
        BooleanBuilder where = searchFilter(userId, condition);
        List<Ledger> pageLedgers = queryFactory
                .selectFrom(ledger)
                .join(ledger.category, category).fetchJoin()
                .where(where)
                .orderBy(searchOrders(pageable.getSort()))
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();
        Long total = queryFactory.select(ledger.count()).from(ledger).where(where).fetchOne();
        return new PageImpl<>(withTags(pageLedgers), pageable, total == null ? 0 : total);
    }

    // 페이지에 속한 거래들의 태그 연결을 쿼리 한 번으로 가져온다. 거래들은 이미 관리 상태이므로 fetch join이
    // tagLinks를 채우고, 이 행들은 페이징하지 않으므로 컬렉션 fetch join이 거래의 태그를 잘라내지 않는다.
    private List<Ledger> withTags(List<Ledger> pageLedgers) {
        if (pageLedgers.isEmpty()) {
            return pageLedgers;
        }
        List<Long> ids = pageLedgers.stream().map(Ledger::getId).toList();
        queryFactory
                .selectFrom(ledger)
                .leftJoin(ledger.tagLinks, ledgerTag).fetchJoin()
                .leftJoin(ledgerTag.tag, tag).fetchJoin()
                .where(ledger.id.in(ids))
                .fetch();
        return pageLedgers;
    }

    private BooleanBuilder searchFilter(Long userId, LedgerSearchCondition condition) {
        BooleanBuilder where = new BooleanBuilder(ledger.userId.eq(userId));
        if (condition.from() != null) {
            where.and(ledger.ledgerDate.goe(condition.from()));
        }
        if (condition.to() != null) {
            where.and(ledger.ledgerDate.loe(condition.to()));
        }
        if (condition.type() != null) {
            where.and(ledger.type.eq(condition.type()));
        }
        if (condition.categoryId() != null) {
            where.and(ledger.category.id.eq(condition.categoryId()));
        }
        if (condition.tagId() != null) {
            where.and(JPAExpressions.selectOne().from(ledgerTag)
                    .where(ledgerTag.ledger.eq(ledger), ledgerTag.tag.id.eq(condition.tagId())).exists());
        }
        if (condition.keyword() != null) {
            where.and(ledger.memo.likeIgnoreCase(LikePattern.contains(condition.keyword()), LikePattern.ESCAPE));
        }
        return where;
    }

    private OrderSpecifier<?>[] searchOrders(Sort sort) {
        List<OrderSpecifier<?>> orders = new ArrayList<>();
        for (Sort.Order order : sort) {
            ComparableExpressionBase<?> path = "amount".equals(order.getProperty()) ? ledger.amount : ledger.ledgerDate;
            orders.add(order.isAscending() ? path.asc() : path.desc());
        }
        orders.add(ledger.id.desc());
        return orders.toArray(OrderSpecifier[]::new);
    }
}
