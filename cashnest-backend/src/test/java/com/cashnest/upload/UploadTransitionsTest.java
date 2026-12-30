package com.cashnest.upload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cashnest.upload.domain.DuplicateCheck;
import com.cashnest.upload.domain.DuplicateStatus;
import com.cashnest.upload.domain.UploadFailureCode;
import com.cashnest.upload.service.UploadRecovery;
import com.cashnest.upload.service.UploadResult;
import com.cashnest.upload.service.UploadTransitions;
import java.sql.Date;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Autowired;

/** 데이터 모델 §8 '상태 변경과 사용량'의 일곱 가지와 필수 테스트 (4)~(6). 다른 사용량 2회를 두고 예약 1회(합 3)로 시작한다. */
class UploadTransitionsTest extends UploadTestSupport {

    @Autowired
    private UploadTransitions transitions;

    @Autowired
    private UploadRecovery recovery;

    private long reservedUser(String periodStart) throws Exception {
        long userId = newUserId();
        setUsage(userId, periodStart, 3);
        return userId;
    }

    private static UploadResult.Completed done() {
        return completed(DuplicateCheck.DONE, errorCandidate(2), duplicateCandidate(3, DuplicateStatus.SUSPECTED),
                duplicateCandidate(4, DuplicateStatus.UNCHECKED));
    }

    private Instanted times(long uploadId) {
        return jdbc.queryForObject("SELECT finished_at, expires_at FROM uploads WHERE id = ?",
                (rs, n) -> new Instanted(rs.getObject(1, OffsetDateTime.class), rs.getObject(2, OffsetDateTime.class)),
                uploadId);
    }

    private record Instanted(OffsetDateTime finishedAt, OffsetDateTime expiresAt) {
    }

    @Test
    @DisplayName("처리 시작은 QUEUED만 PROCESSING으로 바꾸고 예약은 그대로다")
    void startChangesOnlyQueuedRows() throws Exception {
        long userId = reservedUser(TODAY);
        long uploadId = insertActive(userId, "QUEUED", "TEXT", TODAY);

        assertThat(transitions.start(uploadId)).isTrue();

        assertThat(statusOf(uploadId)).isEqualTo("PROCESSING");
        assertThat(transitions.start(uploadId)).isFalse();
        assertThat(row(uploadId).get("usage_period_start")).isEqualTo(Date.valueOf(TODAY));
        assertThat(used(userId)).isEqualTo(3);
    }

    @Test
    @DisplayName("완성은 PROCESSING에서만 READY와 후보를 저장하고 예약을 확정한다")
    void completeStoresCandidatesAndKeepsTheUsage() throws Exception {
        long userId = reservedUser(TODAY);
        long uploadId = insertActive(userId, "QUEUED", "TEXT", TODAY);
        assertThat(transitions.complete(uploadId, done())).isFalse();
        assertThat(statusOf(uploadId)).isEqualTo("QUEUED");

        assertThat(transitions.start(uploadId)).isTrue();
        assertThat(transitions.complete(uploadId, done())).isTrue();

        Map<String, Object> row = row(uploadId);
        assertThat(row.get("status")).isEqualTo("READY");
        assertThat(row.get("candidate_count")).isEqualTo(3);
        assertThat(row.get("error_count")).isEqualTo(1);
        assertThat(row.get("duplicate_count")).as("SUSPECTED만 센다").isEqualTo(1);
        assertThat(row.get("duplicate_check")).isEqualTo("DONE");
        assertThat(row.get("usage_period_start")).isNull();
        assertThat((String) row.get("result")).contains("\"rowNumber\"", "\"ledgerDate\":\"2026-12-01\"", "SUSPECTED");
        Instanted times = times(uploadId);
        assertThat(times.finishedAt().toInstant()).isEqualTo(clock.instant());
        assertThat(times.expiresAt().toInstant()).isEqualTo(clock.instant().plusSeconds(7 * 24 * 3600));
        assertThat(used(userId)).isEqualTo(3);
        assertThat(transitions.complete(uploadId, done())).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"QUEUED", "PROCESSING"})
    @DisplayName("템플릿의 중복 확인 실패는 READY로 바꾸고 예약을 한 번만 돌려준다")
    void templateDuplicateFailureRefunds(String status) throws Exception {
        long userId = reservedUser(TODAY);
        long uploadId = insertActive(userId, status, "TEMPLATE", TODAY);
        UploadResult.Completed failed = completed(DuplicateCheck.FAILED,
                duplicateCandidate(2, DuplicateStatus.UNCHECKED));

        assertThat(transitions.complete(uploadId, failed)).isTrue();

        assertThat(statusOf(uploadId)).isEqualTo("READY");
        assertThat(row(uploadId).get("duplicate_check")).isEqualTo("FAILED");
        assertThat(used(userId)).isEqualTo(2);
        assertThat(transitions.complete(uploadId, failed)).isFalse();
        assertThat(used(userId)).isEqualTo(2);
    }

    @Test
    @DisplayName("템플릿이 아닌 입력의 중복 확인 실패는 1회를 유지한다")
    void duplicateFailureOfOtherSourcesKeepsTheUsage() throws Exception {
        long userId = reservedUser(TODAY);
        long uploadId = insertActive(userId, "PROCESSING", "RECEIPT", TODAY);

        assertThat(transitions.complete(uploadId, completed(DuplicateCheck.FAILED))).isTrue();

        assertThat(used(userId)).isEqualTo(3);
    }

    @ParameterizedTest
    @ValueSource(strings = {"QUEUED", "PROCESSING"})
    @DisplayName("처리 실패는 FAILED로 바꾸고 한 번만 돌려준다")
    void failRefundsOnce(String status) throws Exception {
        long userId = reservedUser(TODAY);
        long uploadId = insertActive(userId, status, "TEXT", TODAY);

        assertThat(transitions.fail(uploadId, UploadFailureCode.AI_UNAVAILABLE)).isTrue();

        Map<String, Object> row = row(uploadId);
        assertThat(row.get("status")).isEqualTo("FAILED");
        assertThat(row.get("failure_code")).isEqualTo("AI_UNAVAILABLE");
        assertThat(row.get("usage_period_start")).isNull();
        assertThat(times(uploadId).expiresAt().toInstant()).isEqualTo(clock.instant().plusSeconds(7 * 24 * 3600));
        assertThat(used(userId)).isEqualTo(2);
        assertThat(transitions.fail(uploadId, UploadFailureCode.PROCESSING_ERROR)).isFalse();
        assertThat(used(userId)).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"QUEUED", "PROCESSING"})
    @DisplayName("취소는 내 진행 중 행만 지우고 한 번만 돌려준다")
    void cancelDeletesOnlyMyActiveRow(String status) throws Exception {
        long userId = reservedUser(TODAY);
        long uploadId = insertActive(userId, status, "TEXT", TODAY);

        assertThat(transitions.cancel(newUserId(), uploadId)).isFalse();
        assertThat(statusOf(uploadId)).isEqualTo(status);
        assertThat(transitions.cancel(userId, uploadId)).isTrue();

        assertThat(row(uploadId)).isNull();
        assertThat(used(userId)).isEqualTo(2);
        assertThat(transitions.cancel(userId, uploadId)).isFalse();
        assertThat(used(userId)).isEqualTo(2);
    }

    @Test
    @DisplayName("접수 되돌리기는 QUEUED만 지운다")
    void revertDeletesOnlyQueuedRows() throws Exception {
        long userId = reservedUser(TODAY);
        long processing = insertActive(userId, "PROCESSING", "TEXT", TODAY);
        assertThat(transitions.revert(processing)).isFalse();
        assertThat(used(userId)).isEqualTo(3);

        long other = reservedUser(TODAY);
        long queued = insertActive(other, "QUEUED", "TEXT", TODAY);
        assertThat(transitions.revert(queued)).isTrue();

        assertThat(row(queued)).isNull();
        assertThat(used(other)).isEqualTo(2);
    }

    @Test
    @DisplayName("예약이 없는 업로드는 상태만 바꾼다")
    void rowsWithoutReservationDoNotRefund() throws Exception {
        long userId = reservedUser(TODAY);
        long uploadId = insertActive(userId, "QUEUED", "TEMPLATE", null);

        assertThat(transitions.cancel(userId, uploadId)).isTrue();

        assertThat(used(userId)).isEqualTo(3);
    }

    @Test
    @DisplayName("(규칙 3-5) 재시작 정리는 진행 중만 SERVER_STOPPED로 바꾸고 1회만 돌려주며 두 번 불러도 같다")
    void recoveryFailsActiveRowsOnce() throws Exception {
        long queuedUser = reservedUser(TODAY);
        long queued = insertActive(queuedUser, "QUEUED", "TEXT", TODAY);
        long processingUser = reservedUser(TODAY);
        long processing = insertActive(processingUser, "PROCESSING", "TEXT", TODAY);
        long ready = insertReady(processingUser);

        assertThat(recovery.recover()).isEqualTo(2);
        assertThat(recovery.recover()).isZero();

        for (long uploadId : List.of(queued, processing)) {
            assertThat(row(uploadId).get("status")).isEqualTo("FAILED");
            assertThat(row(uploadId).get("failure_code")).isEqualTo("SERVER_STOPPED");
        }
        assertThat(statusOf(ready)).isEqualTo("READY");
        assertThat(used(queuedUser)).isEqualTo(2);
        assertThat(used(processingUser)).isEqualTo(2);
    }

    @Test
    @DisplayName("재시작 정리는 웹 요청을 받기 전에 불리는 SmartInitializingSingleton이다")
    void recoveryRunsBeforeTheWebServerStarts() {
        assertThat((Object) recovery).isInstanceOf(SmartInitializingSingleton.class);
    }

    @Test
    @DisplayName("재시작 정리에서 한 건이 실패해도 나머지를 계속하고 예외를 던지지 않는다")
    void recoveryContinuesAfterAFailedRow() throws Exception {
        long broken = reservedUser(TODAY);
        long brokenUpload = insertActive(broken, "PROCESSING", "TEXT", TODAY);
        long healthy = reservedUser(TODAY);
        long healthyUpload = insertActive(healthy, "QUEUED", "TEXT", TODAY);
        rejectUsageDecrement(broken);

        assertThat(recovery.recover()).isEqualTo(1);

        assertThat(statusOf(brokenUpload)).isEqualTo("PROCESSING");
        assertThat(used(broken)).isEqualTo(3);
        assertThat(statusOf(healthyUpload)).isEqualTo("FAILED");
        assertThat(used(healthy)).isEqualTo(2);
    }

    @Test
    @DisplayName("(5) 사용량 감소가 실패하면 상태도 그대로다")
    void stateIsRolledBackWhenTheRefundFails() throws Exception {
        long userId = reservedUser(TODAY);
        long uploadId = insertActive(userId, "PROCESSING", "TEMPLATE", TODAY);
        rejectUsageDecrement(userId);

        assertThatThrownBy(() -> transitions.cancel(userId, uploadId)).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> transitions.fail(uploadId, UploadFailureCode.PROCESSING_ERROR))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> transitions.complete(uploadId, completed(DuplicateCheck.FAILED)))
                .isInstanceOf(RuntimeException.class);

        assertThat(statusOf(uploadId)).isEqualTo("PROCESSING");
        assertThat(row(uploadId).get("usage_period_start")).isEqualTo(Date.valueOf(TODAY));
        assertThat(used(userId)).isEqualTo(3);
    }

    @RepeatedTest(10)
    @DisplayName("(4) 취소·완성·실패·재시작 정리를 동시에 실행하면 하나만 적용된다")
    void onlyOneConcurrentTransitionApplies() throws Exception {
        long userId = reservedUser(TODAY);
        long uploadId = insertActive(userId, "PROCESSING", "TEXT", TODAY);
        List<Callable<Object>> actions = List.of(
                () -> transitions.cancel(userId, uploadId) ? 1 : 0,
                () -> transitions.complete(uploadId, done()) ? 1 : 0,
                () -> transitions.fail(uploadId, UploadFailureCode.PROCESSING_ERROR) ? 1 : 0,
                () -> recovery.recover());

        List<Object> results = atOnce(actions);

        assertThat(results).allSatisfy(result -> assertThat(result).isInstanceOf(Integer.class));
        assertThat(results.stream().mapToInt(result -> (Integer) result).sum()).isEqualTo(1);
        String status = statusOf(uploadId);
        assertThat(used(userId)).isEqualTo("READY".equals(status) ? 3 : 2);
        // 이긴 쪽(actions의 순서)에 맞는 최종 상태인지 확인한다
        int winner = results.indexOf(1);
        assertThat(status).isEqualTo(Arrays.asList(null, "READY", "FAILED", "FAILED").get(winner));
        if ("FAILED".equals(status)) {
            assertThat(row(uploadId).get("failure_code"))
                    .isEqualTo(winner == 2 ? "PROCESSING_ERROR" : "SERVER_STOPPED");
        }
    }

    @Test
    @DisplayName("(6) 전날 예약한 업로드를 다음 날 취소하거나 재시작 정리하면 전날 행에서 뺀다")
    void refundsGoToTheReservedDay() throws Exception {
        long cancelled = reservedUser(TODAY);
        long cancelledUpload = insertActive(cancelled, "QUEUED", "TEXT", TODAY);
        long stopped = reservedUser(TODAY);
        insertActive(stopped, "PROCESSING", "TEXT", TODAY);
        at("2026-12-30T00:00:01+09:00");

        assertThat(transitions.cancel(cancelled, cancelledUpload)).isTrue();
        assertThat(recovery.recover()).isEqualTo(1);

        assertThat(usageRows(cancelled)).containsExactly(TODAY + "|2");
        assertThat(usageRows(stopped)).containsExactly(TODAY + "|2");
    }
}
