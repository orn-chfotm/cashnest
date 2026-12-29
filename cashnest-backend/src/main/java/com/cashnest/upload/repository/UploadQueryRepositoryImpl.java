package com.cashnest.upload.repository;

import static com.cashnest.upload.domain.QUpload.upload;

import com.cashnest.upload.domain.Upload;
import com.cashnest.upload.domain.UploadFailureCode;
import com.cashnest.upload.domain.UploadStatus;
import com.cashnest.upload.dto.UploadReadyValues;
import com.cashnest.upload.dto.UploadReservation;
import com.cashnest.upload.dto.UploadResponse;
import com.querydsl.core.types.ConstructorExpression;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class UploadQueryRepositoryImpl implements UploadQueryRepository {

    private final JPAQueryFactory queryFactory;
    private final EntityManager entityManager;

    @Override
    public long deleteReady(Long userId, Long uploadId, Instant now) {
        return bulk(() -> queryFactory
                .delete(upload)
                .where(mine(userId, uploadId), upload.status.eq(UploadStatus.READY), notExpired(now))
                .execute());
    }

    @Override
    public Optional<UploadStatus> findStatus(Long userId, Long uploadId, Instant now) {
        return Optional.ofNullable(queryFactory
                .select(upload.status)
                .from(upload)
                .where(mine(userId, uploadId), notExpired(now))
                .fetchOne());
    }

    @Override
    public List<UploadResponse> findSummaries(Long userId, Instant now) {
        return queryFactory
                .select(summary())
                .from(upload)
                .where(upload.userId.eq(userId), notExpired(now))
                .orderBy(upload.createdAt.desc(), upload.id.desc())
                .fetch();
    }

    @Override
    public Optional<UploadResponse> findSummary(Long userId, Long uploadId, Instant now) {
        return Optional.ofNullable(queryFactory
                .select(summary())
                .from(upload)
                .where(mine(userId, uploadId), notExpired(now))
                .fetchOne());
    }

    @Override
    public Optional<Upload> findVisible(Long userId, Long uploadId, Instant now) {
        return Optional.ofNullable(queryFactory
                .selectFrom(upload)
                .where(mine(userId, uploadId), notExpired(now))
                .fetchOne());
    }

    @Override
    public boolean existsActive(Long userId) {
        return queryFactory
                .selectOne()
                .from(upload)
                .where(upload.userId.eq(userId), active())
                .fetchFirst() != null;
    }

    @Override
    public long countReady(Long userId, Instant now) {
        Long count = queryFactory
                .select(upload.count())
                .from(upload)
                .where(upload.userId.eq(userId), upload.status.eq(UploadStatus.READY), notExpired(now))
                .fetchOne();
        return count == null ? 0 : count;
    }

    @Override
    public boolean isActive(Long uploadId) {
        return queryFactory
                .selectOne()
                .from(upload)
                .where(upload.id.eq(uploadId), active())
                .fetchFirst() != null;
    }

    @Override
    public Optional<UploadReservation> findReservation(Long uploadId) {
        return reservation(upload.id.eq(uploadId));
    }

    @Override
    public Optional<UploadReservation> findReservation(Long userId, Long uploadId) {
        return reservation(mine(userId, uploadId));
    }

    @Override
    public List<Long> findActiveIds() {
        return queryFactory
                .select(upload.id)
                .from(upload)
                .where(active())
                .fetch();
    }

    @Override
    public long start(Long uploadId, Instant now) {
        return bulk(() -> queryFactory
                .update(upload)
                .set(upload.status, UploadStatus.PROCESSING)
                .set(upload.updatedAt, now)
                .where(upload.id.eq(uploadId), upload.status.eq(UploadStatus.QUEUED))
                .execute());
    }

    @Override
    public long complete(Long uploadId, Collection<UploadStatus> from, UploadReadyValues values) {
        return bulk(() -> queryFactory
                .update(upload)
                .set(upload.status, UploadStatus.READY)
                .set(upload.result, values.result())
                .set(upload.candidateCount, values.candidateCount())
                .set(upload.errorCount, values.errorCount())
                .set(upload.duplicateCount, values.duplicateCount())
                .set(upload.duplicateCheck, values.duplicateCheck())
                .setNull(upload.usagePeriodStart)
                .set(upload.finishedAt, values.finishedAt())
                .set(upload.expiresAt, values.expiresAt())
                .set(upload.updatedAt, values.finishedAt())
                .where(upload.id.eq(uploadId), upload.status.in(from))
                .execute());
    }

    @Override
    public long fail(Long uploadId, UploadFailureCode failureCode, Instant finishedAt, Instant expiresAt) {
        return bulk(() -> queryFactory
                .update(upload)
                .set(upload.status, UploadStatus.FAILED)
                .set(upload.failureCode, failureCode)
                .setNull(upload.usagePeriodStart)
                .set(upload.finishedAt, finishedAt)
                .set(upload.expiresAt, expiresAt)
                .set(upload.updatedAt, finishedAt)
                .where(upload.id.eq(uploadId), active())
                .execute());
    }

    @Override
    public long deleteActive(Long userId, Long uploadId) {
        return bulk(() -> queryFactory
                .delete(upload)
                .where(mine(userId, uploadId), active())
                .execute());
    }

    @Override
    public long deleteQueued(Long uploadId) {
        return bulk(() -> queryFactory
                .delete(upload)
                .where(upload.id.eq(uploadId), upload.status.eq(UploadStatus.QUEUED))
                .execute());
    }

    @Override
    public long deleteFinished(Long userId, Long uploadId, Instant now) {
        return bulk(() -> queryFactory
                .delete(upload)
                .where(mine(userId, uploadId), upload.status.in(UploadStatus.READY, UploadStatus.FAILED),
                        notExpired(now))
                .execute());
    }

    @Override
    public long deleteExpired(Instant now) {
        return bulk(() -> queryFactory
                .delete(upload)
                .where(upload.expiresAt.loe(now))
                .execute());
    }

    private long bulk(LongSupplier statement) {
        entityManager.flush();
        long changed = statement.getAsLong();
        entityManager.clear();
        return changed;
    }

    private Optional<UploadReservation> reservation(BooleanExpression row) {
        return Optional.ofNullable(queryFactory
                .select(Projections.constructor(UploadReservation.class,
                        upload.userId, upload.sourceType, upload.usagePeriodStart))
                .from(upload)
                .where(row)
                .fetchOne());
    }

    private ConstructorExpression<UploadResponse> summary() {
        return Projections.constructor(UploadResponse.class,
                upload.id, upload.fileName, upload.sourceType, upload.status, upload.failureCode,
                upload.candidateCount, upload.errorCount, upload.duplicateCount, upload.duplicateCheck,
                upload.createdAt, upload.finishedAt, upload.expiresAt);
    }

    private BooleanExpression mine(Long userId, Long uploadId) {
        return upload.id.eq(uploadId).and(upload.userId.eq(userId));
    }

    private BooleanExpression active() {
        return upload.status.in(UploadStatus.QUEUED, UploadStatus.PROCESSING);
    }

    private BooleanExpression notExpired(Instant now) {
        return upload.expiresAt.isNull().or(upload.expiresAt.gt(now));
    }
}
