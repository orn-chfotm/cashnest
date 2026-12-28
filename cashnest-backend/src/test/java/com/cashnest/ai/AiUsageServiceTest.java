package com.cashnest.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;

import com.cashnest.ai.domain.AiFeature;
import com.cashnest.ai.service.AiUsageTicket;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 데이터 모델 §7 '차감·취소·동시성'의 서비스 수준 테스트. 한도 기본값은 UPLOAD_SCAN 20, REPORT 5, CHAT 30이다. */
class AiUsageServiceTest extends AiTestSupport {

    @Autowired
    private PlatformTransactionManager transactionManager;

    /** 다른 요청을 흉내 낸다: 별도 스레드(별도 연결)에서 행을 만들고 커밋한다. */
    private void insertByAnotherRequest(long userId, AiFeature feature, String periodStart, int used) throws Exception {
        CompletableFuture.runAsync(() -> insertUsage(userId, feature, periodStart, used)).get(10, TimeUnit.SECONDS);
    }

    @Test
    void firstConsumeCreatesARowWithOneUseAndReturnsItsTicket() throws Exception {
        long userId = newUserId();

        AiUsageTicket ticket = aiUsageService.consume(userId, AiFeature.CHAT);

        assertThat(ticket).isEqualTo(new AiUsageTicket(userId, AiFeature.CHAT, LocalDate.of(2026, 12, 27)));
        assertThat(usageRows(userId)).containsExactly("CHAT|2026-12-27|1");
    }

    @Test
    void reportUsesTheFirstDayOfTheMonthAsPeriodStart() throws Exception {
        long userId = newUserId();

        AiUsageTicket ticket = aiUsageService.consume(userId, AiFeature.REPORT);

        assertThat(ticket.periodStart()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(usageRows(userId)).containsExactly("REPORT|2026-12-01|1");
    }

    @Test
    void consumeAddsOneAndStampsUpdatedAtWithTheClock() throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.CHAT, "2026-12-27", 2);

        aiUsageService.consume(userId, AiFeature.CHAT);

        assertThat(usageRows(userId)).containsExactly("CHAT|2026-12-27|3");
        assertThat(updatedAt(userId)).isEqualTo(Instant.parse("2026-12-27T03:00:00Z"));
    }

    @Test
    void consumeAtTheLimitIsRejectedAndKeepsTheCount() throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.UPLOAD_SCAN, "2026-12-27", 20);

        assertLimitExceeded(() -> aiUsageService.consume(userId, AiFeature.UPLOAD_SCAN));

        assertThat(usageRows(userId)).containsExactly("UPLOAD_SCAN|2026-12-27|20");
    }

    @Test
    void consumeAboveALoweredLimitIsRejectedAndKeepsTheCount() throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.REPORT, "2026-12-01", 8);

        assertLimitExceeded(() -> aiUsageService.consume(userId, AiFeature.REPORT));

        assertThat(usageRows(userId)).containsExactly("REPORT|2026-12-01|8");
    }

    @Test
    void zeroLimitRejectsWithoutCreatingARow() throws Exception {
        long userId = newUserId();
        doReturn(Map.of(AiFeature.UPLOAD_SCAN, 20, AiFeature.REPORT, 5, AiFeature.CHAT, 0))
                .when(limitsSpy).limits();

        assertLimitExceeded(() -> aiUsageService.consume(userId, AiFeature.CHAT));

        assertThat(usageRows(userId)).isEmpty();
    }

    @Test
    @DisplayName("(4) 한 회원의 차감과 취소는 다른 회원, 다른 기능, 다른 기간의 행을 바꾸지 않는다")
    void consumeAndCancelTouchOnlyTheTargetRow() throws Exception {
        long userId = newUserId();
        long otherId = newUserId();
        insertUsage(userId, AiFeature.CHAT, "2026-12-26", 4);
        insertUsage(userId, AiFeature.CHAT, "2026-12-27", 4);
        insertUsage(userId, AiFeature.UPLOAD_SCAN, "2026-12-27", 4);
        insertUsage(otherId, AiFeature.CHAT, "2026-12-27", 7);

        AiUsageTicket ticket = aiUsageService.consume(userId, AiFeature.CHAT);

        assertThat(usageRows(userId)).containsExactly(
                "CHAT|2026-12-26|4", "CHAT|2026-12-27|5", "UPLOAD_SCAN|2026-12-27|4");
        assertThat(usageRows(otherId)).containsExactly("CHAT|2026-12-27|7");

        aiUsageService.cancel(ticket);

        assertThat(usageRows(userId)).containsExactly(
                "CHAT|2026-12-26|4", "CHAT|2026-12-27|4", "UPLOAD_SCAN|2026-12-27|4");
        assertThat(usageRows(otherId)).containsExactly("CHAT|2026-12-27|7");
    }

    @Test
    @DisplayName("(7) 취소하면 1 줄고 updated_at이 Clock의 현재 시각이 된다")
    void cancelSubtractsOneAndStampsUpdatedAtWithTheClock() throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.CHAT, "2026-12-27", 3);

        aiUsageService.cancel(new AiUsageTicket(userId, AiFeature.CHAT, LocalDate.of(2026, 12, 27)));

        assertThat(usageRows(userId)).containsExactly("CHAT|2026-12-27|2");
        assertThat(updatedAt(userId)).isEqualTo(Instant.parse("2026-12-27T03:00:00Z"));
    }

    @Test
    @DisplayName("(7) 0에서 취소해도 0이다")
    void cancelNeverGoesBelowZero() throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.CHAT, "2026-12-27", 0);

        aiUsageService.cancel(new AiUsageTicket(userId, AiFeature.CHAT, LocalDate.of(2026, 12, 27)));

        assertThat(usageRows(userId)).containsExactly("CHAT|2026-12-27|0");
    }

    @Test
    @DisplayName("(8) 23:59:59에 차감하고 00:00:00 뒤에 취소해도 전날 행에서 뺀다")
    void cancelAfterMidnightSubtractsFromTheDayThatWasCharged() throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.CHAT, "2026-12-28", 3);
        at("2026-12-27T23:59:59+09:00");
        AiUsageTicket ticket = aiUsageService.consume(userId, AiFeature.CHAT);
        assertThat(usageRows(userId)).containsExactly("CHAT|2026-12-27|1", "CHAT|2026-12-28|3");

        at("2026-12-28T00:00:00+09:00");
        aiUsageService.cancel(ticket);

        assertThat(usageRows(userId)).containsExactly("CHAT|2026-12-27|0", "CHAT|2026-12-28|3");
    }

    @Test
    @DisplayName("(8) 월말에 차감하고 다음 달에 취소해도 지난달 행에서 뺀다")
    void cancelAfterMonthEndSubtractsFromTheMonthThatWasCharged() throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.REPORT, "2026-12-01", 3);
        at("2026-11-30T23:59:59+09:00");
        AiUsageTicket ticket = aiUsageService.consume(userId, AiFeature.REPORT);
        assertThat(usageRows(userId)).containsExactly("REPORT|2026-11-01|1", "REPORT|2026-12-01|3");

        at("2026-12-01T00:00:00+09:00");
        aiUsageService.cancel(ticket);

        assertThat(usageRows(userId)).containsExactly("REPORT|2026-11-01|0", "REPORT|2026-12-01|3");
    }

    @Test
    @DisplayName("(9) 바깥 트랜잭션을 롤백해도 차감은 남는다")
    void consumeSurvivesARollbackOfTheOuterTransaction() throws Exception {
        long userId = newUserId();

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            aiUsageService.consume(userId, AiFeature.CHAT);
            status.setRollbackOnly();
        });

        assertThat(usageRows(userId)).containsExactly("CHAT|2026-12-27|1");
    }

    @Test
    @DisplayName("(9) 바깥 트랜잭션을 롤백해도 취소는 남는다")
    void cancelSurvivesARollbackOfTheOuterTransaction() throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.CHAT, "2026-12-27", 2);

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            aiUsageService.cancel(new AiUsageTicket(userId, AiFeature.CHAT, LocalDate.of(2026, 12, 27)));
            status.setRollbackOnly();
        });

        assertThat(usageRows(userId)).containsExactly("CHAT|2026-12-27|1");
    }

    @Test
    @DisplayName("(10) 1단계가 0을 돌려준 뒤 조회 전에 다른 요청이 행을 만들면 429가 아니라 차감한다")
    void rowCreatedBetweenIncrementAndLookupIsStillCharged() throws Exception {
        long userId = newUserId();
        AtomicInteger calls = new AtomicInteger();
        doAnswer(invocation -> {
            if (calls.getAndIncrement() == 0) {
                insertByAnotherRequest(userId, AiFeature.CHAT, "2026-12-27", 1);
                return false;
            }
            return invocation.callRealMethod();
        }).when(writerSpy).increment(any(), any(), any(), anyInt());

        aiUsageService.consume(userId, AiFeature.CHAT);

        assertThat(usageRows(userId)).containsExactly("CHAT|2026-12-27|2");
    }

    @Test
    void losingTheFirstInsertRaceStillChargesWhenTheLimitHasRoom() throws Exception {
        long userId = newUserId();
        AtomicInteger inserts = new AtomicInteger();
        doAnswer(invocation -> {
            inserts.incrementAndGet();
            insertByAnotherRequest(userId, AiFeature.CHAT, "2026-12-27", 1);
            return invocation.callRealMethod();
        }).when(writerSpy).insertFirst(any(), any(), any());

        aiUsageService.consume(userId, AiFeature.CHAT);

        assertThat(inserts).hasValue(1);
        assertThat(usageRows(userId)).containsExactly("CHAT|2026-12-27|2");
    }

    @Test
    void losingTheFirstInsertRaceIsLimitExceededWhenNoRoomIsLeft() throws Exception {
        long userId = newUserId();
        doAnswer(invocation -> {
            insertByAnotherRequest(userId, AiFeature.CHAT, "2026-12-27", 30);
            return invocation.callRealMethod();
        }).when(writerSpy).insertFirst(any(), any(), any());

        assertLimitExceeded(() -> aiUsageService.consume(userId, AiFeature.CHAT));

        assertThat(usageRows(userId)).containsExactly("CHAT|2026-12-27|30");
    }

    @Test
    void violationOtherThanTheUniqueConstraintIsNotSwallowed() {
        assertThatThrownBy(() -> aiUsageService.consume(999_999_999L, AiFeature.CHAT))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_ai_usages_user");
    }

    @Test
    @DisplayName("(13) 남은 횟수 1에서 차감, 취소 뒤 다시 차감에 성공한다")
    void consumeSucceedsAgainAfterTheLastUseWasCancelled() throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.REPORT, "2026-12-01", 4);

        AiUsageTicket failed = aiUsageService.consume(userId, AiFeature.REPORT);
        assertLimitExceeded(() -> aiUsageService.consume(userId, AiFeature.REPORT));
        aiUsageService.cancel(failed);
        aiUsageService.consume(userId, AiFeature.REPORT);

        assertThat(usageRows(userId)).containsExactly("REPORT|2026-12-01|5");
    }

    @Test
    void dailyFeatureStartsANewCountAtMidnightEvenWhenTheLimitWasReached() throws Exception {
        long userId = newUserId();
        insertUsage(userId, AiFeature.CHAT, "2026-12-27", 29);
        at("2026-12-27T23:59:59+09:00");
        aiUsageService.consume(userId, AiFeature.CHAT);
        assertLimitExceeded(() -> aiUsageService.consume(userId, AiFeature.CHAT));

        at("2026-12-28T00:00:00+09:00");
        aiUsageService.consume(userId, AiFeature.CHAT);

        assertThat(usageRows(userId)).containsExactly("CHAT|2026-12-27|30", "CHAT|2026-12-28|1");
    }

    @Test
    void monthlyFeatureKeepsOneRowInAMonthAndStartsANewOneOnTheFirstDay() throws Exception {
        long userId = newUserId();
        at("2026-11-01T00:00:00+09:00");
        aiUsageService.consume(userId, AiFeature.REPORT);
        at("2026-11-30T23:59:59+09:00");
        aiUsageService.consume(userId, AiFeature.REPORT);

        at("2026-12-01T00:00:00+09:00");
        aiUsageService.consume(userId, AiFeature.REPORT);

        assertThat(usageRows(userId)).containsExactly("REPORT|2026-11-01|2", "REPORT|2026-12-01|1");
    }

    @Test
    void newYearStartsNewDailyAndMonthlyCounts() throws Exception {
        long userId = newUserId();
        at("2026-12-31T23:59:59+09:00");
        aiUsageService.consume(userId, AiFeature.CHAT);
        aiUsageService.consume(userId, AiFeature.REPORT);

        at("2027-01-01T00:00:00+09:00");
        aiUsageService.consume(userId, AiFeature.CHAT);
        aiUsageService.consume(userId, AiFeature.REPORT);

        assertThat(usageRows(userId)).containsExactly(
                "CHAT|2026-12-31|1", "CHAT|2027-01-01|1", "REPORT|2026-12-01|1", "REPORT|2027-01-01|1");
    }
}
