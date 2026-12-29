package com.cashnest.upload;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.upload.domain.UploadStatus;
import com.cashnest.upload.repository.UploadQueryRepository;
import com.cashnest.upload.service.UploadExpiry;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.config.IntervalTask;
import org.springframework.scheduling.config.ScheduledTask;
import org.springframework.scheduling.config.ScheduledTaskHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 필수 테스트 (10)의 삭제 작업과 저장(PA3)이 쓰는 Repository 메서드. */
class UploadExpiryTest extends UploadTestSupport {

    @Autowired
    private UploadExpiry expiry;

    @Autowired
    private UploadQueryRepository uploadQueryRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    @DisplayName("(10) 삭제 작업은 만료된 행만 지우고 만료 전 행과 진행 중인 행은 남긴다")
    void deletesOnlyExpiredRows() throws Exception {
        long userId = newUserId();
        setUsage(userId, TODAY, 2);
        long expiredReady = insertReady(userId, clock.instant(), "[]");
        long expiredFailed = insertFailed(userId, clock.instant().minus(Duration.ofDays(1)));
        long ready = insertReady(userId, clock.instant().plusSeconds(1), "[]");
        long queued = insertActive(userId, "QUEUED", "TEXT", TODAY);
        long processing = insertActive(newUserId(), "PROCESSING", "TEXT", null);

        assertThat(expiry.deleteExpired()).isEqualTo(2);

        assertThat(row(expiredReady)).isNull();
        assertThat(row(expiredFailed)).isNull();
        assertThat(statusOf(ready)).isEqualTo("READY");
        assertThat(statusOf(queued)).isEqualTo("QUEUED");
        assertThat(statusOf(processing)).isEqualTo("PROCESSING");
        assertThat(used(userId)).isEqualTo(2);
    }

    @Test
    @DisplayName("삭제 작업은 1시간마다, 기동 직후 1번 실행하도록 등록된다")
    void expiryIsScheduledHourlyAndAtStartup() {
        List<IntervalTask> tasks = applicationContext.getBeansOfType(ScheduledTaskHolder.class).values().stream()
                .flatMap(holder -> holder.getScheduledTasks().stream())
                .filter(task -> task.toString().contains("UploadExpiry"))
                .map(ScheduledTask::getTask)
                .filter(IntervalTask.class::isInstance)
                .map(IntervalTask.class::cast)
                .toList();

        assertThat(tasks).singleElement().satisfies(task -> {
            assertThat(task.getIntervalDuration()).isEqualTo(Duration.ofHours(1));
            assertThat(task.getInitialDelayDuration()).isEqualTo(Duration.ZERO);
        });
    }

    private long deleteReady(long userId, long uploadId, Instant now) {
        return new TransactionTemplate(transactionManager)
                .execute(status -> uploadQueryRepository.deleteReady(userId, uploadId, now));
    }

    @Test
    @DisplayName("deleteReady는 내 READY이고 보관 기간이 남은 행만 지우며 호출자의 트랜잭션에 참여한다")
    void deleteReadyRemovesOnlyMyUnexpiredReadyRow() throws Exception {
        long userId = newUserId();
        long ready = insertReady(userId);
        long expired = insertReady(userId, clock.instant(), "[]");
        long failed = insertFailed(userId, clock.instant().plus(Duration.ofDays(1)));

        assertThat(deleteReady(newUserId(), ready, clock.instant())).isZero();
        assertThat(deleteReady(userId, expired, clock.instant())).isZero();
        assertThat(deleteReady(userId, failed, clock.instant())).isZero();
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            assertThat(uploadQueryRepository.deleteReady(userId, ready, clock.instant())).isEqualTo(1);
            status.setRollbackOnly();
        });
        assertThat(row(ready)).isNotNull();
        assertThat(deleteReady(userId, ready, clock.instant())).isEqualTo(1);
        assertThat(row(ready)).isNull();
    }

    @Test
    @DisplayName("findStatus는 내 행의 상태를 돌려주고 만료된 행과 남의 행은 없다")
    void findStatusHidesExpiredAndOthersRows() throws Exception {
        long userId = newUserId();
        long ready = insertReady(userId);
        long expired = insertReady(userId, clock.instant(), "[]");
        long queued = insertActive(userId, "QUEUED", "TEXT", null);

        assertThat(uploadQueryRepository.findStatus(userId, ready, clock.instant())).contains(UploadStatus.READY);
        assertThat(uploadQueryRepository.findStatus(userId, queued, clock.instant())).contains(UploadStatus.QUEUED);
        assertThat(uploadQueryRepository.findStatus(userId, expired, clock.instant())).isEmpty();
        assertThat(uploadQueryRepository.findStatus(newUserId(), ready, clock.instant())).isEmpty();
    }
}
