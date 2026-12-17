package com.cashnest.ledger.repository;

import static com.cashnest.ledger.domain.QLedgerTag.ledgerTag;
import static com.cashnest.ledger.domain.QTag.tag;

import com.cashnest.ledger.dto.QTagSuggestionResponse;
import com.cashnest.ledger.dto.TagSuggestionResponse;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
public class TagQueryRepositoryImpl implements TagQueryRepository {

    private final JPAQueryFactory queryFactory;

    public TagQueryRepositoryImpl(JPAQueryFactory queryFactory) {
        this.queryFactory = queryFactory;
    }

    @Override
    public List<TagSuggestionResponse> findSuggestions(Long userId, String keyword, int limit) {
        JPAQuery<TagSuggestionResponse> query = queryFactory
                .select(new QTagSuggestionResponse(tag.id, tag.name, ledgerTag.count(), ledgerTag.createdAt.max()))
                .from(ledgerTag)
                .join(ledgerTag.tag, tag)
                .where(tag.userId.eq(userId))
                .groupBy(tag.id, tag.name);

        List<OrderSpecifier<?>> orders = new ArrayList<>();
        if (keyword != null) {
            query.where(tag.name.likeIgnoreCase(LikePattern.startsWith(keyword), LikePattern.ESCAPE));
            // the tag named exactly as the keyword is first even when it was used longest ago
            orders.add(new CaseBuilder().when(tag.name.equalsIgnoreCase(keyword)).then(0).otherwise(1).asc());
        }
        orders.add(ledgerTag.createdAt.max().desc());
        orders.add(tag.id.asc());
        return query.orderBy(orders.toArray(OrderSpecifier[]::new)).limit(limit).fetch();
    }
}
