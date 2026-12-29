package com.cashnest.upload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cashnest.category.domain.CategoryType;
import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.support.ApiTestSupport;
import com.cashnest.upload.code.UploadExceptionCode;
import com.cashnest.upload.domain.CandidateDuplicate;
import com.cashnest.upload.domain.CandidateError;
import com.cashnest.upload.domain.DuplicateCheck;
import com.cashnest.upload.domain.DuplicateMatch;
import com.cashnest.upload.domain.DuplicateSource;
import com.cashnest.upload.domain.DuplicateStatus;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.domain.UploadSourceType;
import com.cashnest.upload.dto.UploadResponse;
import com.cashnest.upload.service.UploadDraft;
import com.cashnest.upload.service.UploadIntakeService;
import com.cashnest.upload.service.UploadQueue;
import com.cashnest.upload.service.UploadResult;
import com.cashnest.upload.service.UploadWork;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.TestPropertySource;

/**
 * 업로드 테스트의 공용 기반(BE 테스트 규칙 3). 대기 자리는 2다. 테스트 트랜잭션을 쓰지 않으며 테스트가 끝나면 대역의
 * 대기를 풀고 실행기를 비운 뒤 업로드 행을 모두 지운다.
 */
@Import(UploadTestSupport.ClockTestConfig.class)
@TestPropertySource(properties = "cashnest.upload.queue-capacity=2")
abstract class UploadTestSupport extends ApiTestSupport {

    protected static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    protected static final String TODAY = "2026-12-29";
    protected static final Duration TIMEOUT = Duration.ofSeconds(10);

    @Autowired
    protected UploadIntakeService intake;

    @Autowired
    protected UploadQueue queue;

    @Autowired
    protected MutableClock clock;

    private final List<FakeWork> works = new CopyOnWriteArrayList<>();
    private final List<String> triggers = new ArrayList<>();
    private static final AtomicInteger TRIGGER_SEQUENCE = new AtomicInteger();

    @BeforeEach
    void resetClockAndRows() {
        at("2026-12-29T12:00:00+09:00");
        jdbc.update("DELETE FROM uploads");
    }

    @AfterEach
    void releaseAndCleanUp() {
        works.forEach(FakeWork::release);
        if (works.stream().anyMatch(FakeWork::isStarted) && !queue.isShuttingDown()) {
            drainQueue();
        }
        triggers.forEach(this::dropTrigger);
        triggers.clear();
        jdbc.update("DELETE FROM uploads");
    }

    protected void at(String offsetDateTime) {
        clock.set(OffsetDateTime.parse(offsetDateTime).toInstant());
    }

    // ---- 회원 ----

    protected record Member(long id, Cookie access) {
    }

    protected long newUserId() throws Exception {
        return signupAndGetId(uniqueEmail());
    }

    protected Member newMember() throws Exception {
        String email = uniqueEmail();
        long id = signupAndGetId(email);
        return new Member(id, cookieOf(loginOk(email), "access_token"));
    }

    // ---- 접수 내용과 대역 ----

    /** release()를 부를 때까지 처리 중에 머무르는 작업. */
    protected final class FakeWork implements UploadWork {

        private final CountDownLatch started = new CountDownLatch(1);
        private final CountDownLatch released = new CountDownLatch(1);
        private final Supplier<UploadResult> result;
        final AtomicInteger calls = new AtomicInteger();
        final AtomicBoolean activeAtStart = new AtomicBoolean();
        final AtomicBoolean activeAfterRelease = new AtomicBoolean();
        volatile boolean daemonThread;

        private FakeWork(Supplier<UploadResult> result) {
            this.result = result;
        }

        @Override
        public UploadResult run(BooleanSupplier active) {
            calls.incrementAndGet();
            daemonThread = Thread.currentThread().isDaemon();
            activeAtStart.set(active.getAsBoolean());
            started.countDown();
            await(released);
            activeAfterRelease.set(active.getAsBoolean());
            return result.get();
        }

        void release() {
            released.countDown();
        }

        boolean isStarted() {
            return started.getCount() == 0;
        }

        void awaitStarted() {
            await(started);
        }
    }

    protected static void await(CountDownLatch latch) {
        try {
            if (!latch.await(TIMEOUT.toSeconds(), TimeUnit.SECONDS)) {
                throw new AssertionError("정한 시간 안에 신호가 오지 않았다");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted");
        }
    }

    /** 멈춰 있는 작업. release하면 result를 돌려준다(result가 예외를 던지면 작업이 던진다). */
    protected FakeWork gated(Supplier<UploadResult> result) {
        FakeWork work = new FakeWork(result);
        works.add(work);
        return work;
    }

    protected FakeWork gated() {
        return gated(() -> completed(DuplicateCheck.NOT_NEEDED));
    }

    /** 바로 끝나는 작업. */
    protected FakeWork immediate(Supplier<UploadResult> result) {
        FakeWork work = gated(result);
        work.release();
        return work;
    }

    protected static UploadResult.Completed completed(DuplicateCheck check, UploadCandidate... candidates) {
        return new UploadResult.Completed(List.of(candidates), check);
    }

    protected static UploadCandidate candidate(int rowNumber, Long categoryId, CategoryType type) {
        return new UploadCandidate(rowNumber, type, LocalDate.of(2026, 12, 1), 12000L, categoryId,
                categoryId != null, "행복식당", null, List.of(), null);
    }

    protected static UploadCandidate errorCandidate(int rowNumber) {
        return new UploadCandidate(rowNumber, null, null, null, null, false, null, null,
                List.of(new CandidateError("ledgerDate", "날짜로 읽을 수 없습니다.")), null);
    }

    protected static UploadCandidate duplicateCandidate(int rowNumber, DuplicateStatus status) {
        DuplicateMatch match = new DuplicateMatch(DuplicateSource.LEDGER, null, LocalDate.of(2026, 12, 1),
                CategoryType.EXPENSE, 12000L, "행복식당 점심", "식비");
        return new UploadCandidate(rowNumber, CategoryType.EXPENSE, LocalDate.of(2026, 12, 1), 12000L, null, false,
                "행복식당", "카드", List.of(), new CandidateDuplicate(status,
                        status == DuplicateStatus.SUSPECTED ? "같은 날 같은 금액입니다." : null, 1, List.of(match)));
    }

    protected static UploadDraft aiDraft(UploadWork work) {
        return new UploadDraft("card.xlsx", UploadSourceType.SPREADSHEET, null, work);
    }

    /** 비교할 쌍이 없는 템플릿. */
    protected static UploadDraft plainTemplate() {
        return new UploadDraft("template.xlsx", UploadSourceType.TEMPLATE,
                completed(DuplicateCheck.NOT_NEEDED, candidate(2, null, CategoryType.EXPENSE)), null);
    }

    /** 비교할 쌍이 있는 템플릿. 거절 대신 쓸 readyResult는 FAILED다. */
    protected static UploadDraft pairedTemplate(UploadWork work) {
        return new UploadDraft("template.xlsx", UploadSourceType.TEMPLATE,
                completed(DuplicateCheck.FAILED, duplicateCandidate(2, DuplicateStatus.UNCHECKED)), work);
    }

    protected UploadResponse accept(long userId, UploadDraft draft) {
        UploadResponse response = intake.accept(userId, draft);
        assertThat(response.id()).as("접수 응답의 id").isNotNull();
        return response;
    }

    protected static void assertRejected(ThrowingCallable call, Object code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ApplicationException.class,
                e -> assertThat(e.getExceptionCode()).isEqualTo(code));
    }

    protected static void assertQueueFull(ThrowingCallable call) {
        assertRejected(call, UploadExceptionCode.UPLOAD_QUEUE_FULL);
    }

    // ---- 행과 사용량 ----

    protected Map<String, Object> row(long uploadId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT * FROM uploads WHERE id = ?", uploadId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    protected String statusOf(long uploadId) {
        Map<String, Object> row = row(uploadId);
        return row == null ? null : (String) row.get("status");
    }

    protected int uploadCount(long userId) {
        return jdbc.queryForObject("SELECT count(*) FROM uploads WHERE user_id = ?", Integer.class, userId);
    }

    protected void awaitStatus(long uploadId, String status) {
        awaitUntil(() -> status.equals(statusOf(uploadId)));
        assertThat(statusOf(uploadId)).isEqualTo(status);
    }

    private static void awaitUntil(BooleanSupplier condition) {
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) {
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
        }
    }

    /** 앞에 넘긴 작업이 모두 끝날 때까지 기다린다. 동시 처리 1개와 FIFO를 이용해 표시 작업을 뒤에 넣는다. */
    protected void drainQueue() {
        CountDownLatch marker = new CountDownLatch(1);
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (!queue.offer(-1L, marker::countDown)) {
            assertThat(System.nanoTime()).as("실행기에 자리가 나지 않는다").isLessThan(deadline);
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
        }
        await(marker);
    }

    protected int used(long userId) {
        return jdbc.queryForObject(
                "SELECT COALESCE(SUM(used_count), 0) FROM ai_usages WHERE user_id = ? AND feature = 'UPLOAD_SCAN'",
                Integer.class, userId);
    }

    /** 회원의 업로드 사용량 행을 "기간 시작일|사용량"으로 돌려준다. */
    protected List<String> usageRows(long userId) {
        return jdbc.queryForList("SELECT period_start || '|' || used_count FROM ai_usages "
                + "WHERE user_id = ? AND feature = 'UPLOAD_SCAN' ORDER BY period_start", String.class, userId);
    }

    protected void setUsage(long userId, String periodStart, int usedCount) {
        jdbc.update("INSERT INTO ai_usages (user_id, feature, period_start, used_count, created_at, updated_at) "
                + "VALUES (?, 'UPLOAD_SCAN', ?, ?, now(), now())", userId, LocalDate.parse(periodStart), usedCount);
    }

    // ---- 행 직접 넣기 ----

    private OffsetDateTime utc(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }

    protected long insertActive(long userId, String status, String sourceType, String usagePeriodStart) {
        return jdbc.queryForObject("""
                INSERT INTO uploads (user_id, status, source_type, file_name, usage_period_start, created_at, updated_at)
                VALUES (?, ?, ?, 'card.xlsx', ?, ?, ?) RETURNING id
                """, Long.class, userId, status, sourceType,
                usagePeriodStart == null ? null : LocalDate.parse(usagePeriodStart), utc(clock.instant()),
                utc(clock.instant()));
    }

    protected long insertReady(long userId, Instant expiresAt, String result) {
        Instant finished = expiresAt.minus(Duration.ofDays(7));
        return jdbc.queryForObject("""
                INSERT INTO uploads (user_id, status, source_type, file_name, duplicate_check, result,
                    candidate_count, error_count, duplicate_count, finished_at, expires_at, created_at, updated_at)
                VALUES (?, 'READY', 'TEXT', 'memo.txt', 'NOT_NEEDED', ?, 0, 0, 0, ?, ?, ?, ?) RETURNING id
                """, Long.class, userId, result, utc(finished), utc(expiresAt), utc(finished), utc(finished));
    }

    protected long insertReady(long userId) {
        return insertReady(userId, clock.instant().plus(Duration.ofDays(7)), "[]");
    }

    protected long insertFailed(long userId, Instant expiresAt) {
        Instant finished = expiresAt.minus(Duration.ofDays(7));
        return jdbc.queryForObject("""
                INSERT INTO uploads (user_id, status, source_type, file_name, failure_code, finished_at, expires_at,
                    created_at, updated_at)
                VALUES (?, 'FAILED', 'RECEIPT', 'r.jpg', 'PROCESSING_ERROR', ?, ?, ?, ?) RETURNING id
                """, Long.class, userId, utc(finished), utc(expiresAt), utc(finished), utc(finished));
    }

    // ---- 실패 주입(DB trigger) ----

    /** 그 회원의 사용량 감소를 DB가 거절하게 한다. 테스트가 끝나면 지운다. */
    protected void rejectUsageDecrement(long userId) {
        createTrigger("BEFORE UPDATE ON ai_usages",
                "NEW.used_count < OLD.used_count AND OLD.user_id = " + userId);
    }

    /** 그 회원의 업로드 저장을 DB가 거절하게 한다. */
    protected void rejectUploadInsert(long userId) {
        createTrigger("BEFORE INSERT ON uploads", "NEW.user_id = " + userId);
    }

    private void createTrigger(String event, String condition) {
        String name = "upload_test_reject_" + TRIGGER_SEQUENCE.incrementAndGet();
        jdbc.execute("CREATE FUNCTION " + name + "() RETURNS trigger LANGUAGE plpgsql AS "
                + "'BEGIN RAISE EXCEPTION ''rejected by test''; END'");
        jdbc.execute("CREATE TRIGGER " + name + " " + event + " FOR EACH ROW WHEN (" + condition
                + ") EXECUTE FUNCTION " + name + "()");
        triggers.add(name);
    }

    private void dropTrigger(String name) {
        jdbc.execute("DROP FUNCTION IF EXISTS " + name + "() CASCADE");
    }

    // ---- 동시 실행 ----

    /** 작업들을 한꺼번에 출발시키고 순서대로 결과를 돌려준다. 예외는 결과로 돌려준다. */
    protected List<Object> atOnce(List<Callable<Object>> actions) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(actions.size());
        try {
            CountDownLatch ready = new CountDownLatch(actions.size());
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Object>> futures = new ArrayList<>();
            for (Callable<Object> action : actions) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    await(start);
                    try {
                        return action.call();
                    } catch (Throwable e) {
                        return e;
                    }
                }));
            }
            await(ready);
            start.countDown();
            List<Object> results = new ArrayList<>();
            for (Future<Object> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            executor.shutdownNow();
        }
    }

    /** 테스트가 시각을 바꾸는 Asia/Seoul Clock. */
    static final class MutableClock extends Clock {

        private volatile Instant instant = Instant.parse("2026-12-29T03:00:00Z");

        void set(Instant value) {
            this.instant = value;
        }

        @Override
        public ZoneId getZone() {
            return SEOUL;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(instant, zone);
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    @TestConfiguration
    static class ClockTestConfig {

        @Bean
        @Primary
        MutableClock mutableClock() {
            return new MutableClock();
        }
    }
}
