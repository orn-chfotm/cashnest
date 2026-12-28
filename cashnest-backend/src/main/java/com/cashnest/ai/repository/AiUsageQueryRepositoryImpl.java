package com.cashnest.ai.repository;

import static com.cashnest.ai.domain.QAiUsage.aiUsage;

import com.cashnest.ai.domain.AiFeature;
import com.cashnest.ai.domain.AiUsage;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AiUsageQueryRepositoryImpl implements AiUsageQueryRepository {

    private final JPAQueryFactory queryFactory;
    private final EntityManager entityManager;
    private final Clock clock;

    @Override
    public long incrementBelowLimit(Long userId, AiFeature feature, LocalDate periodStart, int limit) {
        entityManager.flush();
        long updated = queryFactory
                .update(aiUsage)
                .set(aiUsage.usedCount, aiUsage.usedCount.add(1))
                .set(aiUsage.updatedAt, Instant.now(clock))
                .where(rowOf(userId, feature, periodStart), aiUsage.usedCount.lt(limit))
                .execute();
        entityManager.clear();
        return updated;
    }

    @Override
    public long decrementAboveZero(Long userId, AiFeature feature, LocalDate periodStart) {
        entityManager.flush();
        long updated = queryFactory
                .update(aiUsage)
                .set(aiUsage.usedCount, aiUsage.usedCount.subtract(1))
                .set(aiUsage.updatedAt, Instant.now(clock))
                .where(rowOf(userId, feature, periodStart), aiUsage.usedCount.gt(0))
                .execute();
        entityManager.clear();
        return updated;
    }

    @Override
    public boolean exists(Long userId, AiFeature feature, LocalDate periodStart) {
        return queryFactory
                .selectOne()
                .from(aiUsage)
                .where(rowOf(userId, feature, periodStart))
                .fetchFirst() != null;
    }

    @Override
    public List<AiUsage> findByPeriodStarts(Long userId, Collection<LocalDate> periodStarts) {
        return queryFactory
                .selectFrom(aiUsage)
                .where(aiUsage.userId.eq(userId), aiUsage.periodStart.in(periodStarts))
                .fetch();
    }

    private BooleanExpression rowOf(Long userId, AiFeature feature, LocalDate periodStart) {
        return aiUsage.userId.eq(userId)
                .and(aiUsage.feature.eq(feature))
                .and(aiUsage.periodStart.eq(periodStart));
    }
}
