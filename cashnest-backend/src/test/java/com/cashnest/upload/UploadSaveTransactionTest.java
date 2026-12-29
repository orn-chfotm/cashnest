package com.cashnest.upload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;

import com.cashnest.ledger.LedgerSqlHook;
import jakarta.servlet.http.Cookie;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/** 저장의 원자성, 동시 요청, 처리 중 카테고리 삭제, 카테고리 조회 수. */
class UploadSaveTransactionTest extends UploadSaveTestSupport {

    @Autowired
    private DataSource dataSource;

    @AfterEach
    void dropLedgerTrigger() {
        jdbc.execute("DROP FUNCTION IF EXISTS upload_save_test_reject() CASCADE");
    }

    private int status(Member member, long uploadId, String requestBody) throws Exception {
        return save(member, uploadId, requestBody).andReturn().getResponse().getStatus();
    }

    private int discardStatus(Member member, long uploadId) throws Exception {
        MvcResult result = mockMvc.perform(delete("/api/uploads/" + uploadId)
                        .cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN), member.access())
                        .header("X-XSRF-TOKEN", CSRF_TOKEN))
                .andReturn();
        return result.getResponse().getStatus();
    }

    /**
     * 업로드 행을 다른 연결에서 잠근 채 요청을 하나씩 보내 모두 그 잠금에서 기다리게 한 뒤 푼다. 그래서 요청이 반드시
     * 겹친다. 반환값은 요청 순서대로의 상태 코드다.
     */
    private List<Integer> runWhileUploadIsLocked(long uploadId, List<Callable<Integer>> requests) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(requests.size());
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            try (Connection connection = dataSource.getConnection()) {
                connection.setAutoCommit(false);
                try (Statement statement = connection.createStatement()) {
                    statement.execute("SELECT id FROM uploads WHERE id = " + uploadId + " FOR UPDATE");
                    for (Callable<Integer> request : requests) {
                        Future<Integer> future = executor.submit(request);
                        futures.add(future);
                        awaitBlocked(futures.size(), future);
                    }
                    assertThat(lockWaiters()).as("업로드 행 잠금을 기다리는 요청 수").isEqualTo(requests.size());
                } finally {
                    connection.rollback();
                }
            }
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : futures) {
                statuses.add(future.get(30, TimeUnit.SECONDS));
            }
            return statuses;
        } finally {
            executor.shutdownNow();
        }
    }

    // 요청이 잠금에 걸리거나(정상) 잠금 없이 끝날 때까지 기다린다
    private void awaitBlocked(int expected, Future<Integer> latest) {
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (lockWaiters() < expected && !latest.isDone() && System.nanoTime() < deadline) {
            LockSupport.parkNanos(Duration.ofMillis(10).toNanos());
        }
    }

    private int lockWaiters() {
        return jdbc.queryForObject("SELECT count(*) FROM pg_stat_activity WHERE datname = current_database() "
                + "AND wait_event_type = 'Lock' AND query ILIKE '%uploads%'", Integer.class);
    }

    @Test
    @DisplayName("(8) 같은 업로드를 동시에 저장하면 하나만 201, 다른 하나는 404이고 거래는 한 번만 생긴다")
    void concurrentSavesStoreTheLedgersOnce() throws Exception {
        Member member = newMember();
        long uploadId = insertReady(member.id());
        String request = body(item(foodOf(member)), item(foodOf(member)));
        Callable<Integer> save = () -> status(member, uploadId, request);

        List<Integer> statuses = runWhileUploadIsLocked(uploadId, List.of(save, save));

        assertThat(statuses).containsExactlyInAnyOrder(201, 404);
        assertThat(ledgerCount(member.id())).isEqualTo(2);
        assertThat(row(uploadId)).isNull();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("저장과 버리기가 겹치면 먼저 지운 쪽만 성공하고, 버리기가 이기면 거래가 없다")
    void saveAndDiscardDoNotBothSucceed(boolean saveFirst) throws Exception {
        Member member = newMember();
        long uploadId = insertReady(member.id());
        String request = body(item(foodOf(member)));
        Callable<Integer> save = () -> status(member, uploadId, request);
        Callable<Integer> discard = () -> discardStatus(member, uploadId);

        List<Integer> statuses = runWhileUploadIsLocked(uploadId,
                saveFirst ? List.of(save, discard) : List.of(discard, save));

        int saveStatus = statuses.get(saveFirst ? 0 : 1);
        int discardStatus = statuses.get(saveFirst ? 1 : 0);
        assertThat(List.of(saveStatus, discardStatus)).isIn(List.of(201, 404), List.of(404, 204));
        assertThat(ledgerCount(member.id())).isEqualTo(saveStatus == 201 ? 1 : 0);
        assertThat(row(uploadId)).isNull();
    }

    @Test
    @DisplayName("저장하는 도중 카테고리가 삭제되면 404 CATEGORY_NOT_FOUND, details는 비고 업로드가 남는다")
    void categoryDeletedWhileSavingIsNotFound() throws Exception {
        Member member = newMember();
        long food = foodOf(member);
        long transport = categoryId(member.id(), "EXPENSE", "교통");
        long uploadId = insertReady(member.id());
        Map<String, Object> before = row(uploadId);
        // 기존 거래 테스트의 방식: 카테고리를 조회한 뒤 첫 INSERT 직전에 다른 연결에서 삭제한다
        LedgerSqlHook.arm("insert into ledgers", () -> jdbc.update("DELETE FROM categories WHERE id = ?", transport));

        List<String> details = errorDetails(save(member, uploadId, body(item(food), item(transport))),
                404, "CATEGORY_NOT_FOUND", CATEGORY_NOT_FOUND_MESSAGE);

        assertThat(LedgerSqlHook.fired()).as("INSERT 직전에 삭제했다").isTrue();
        assertThat(details).isEmpty();
        assertNothingSaved(member, uploadId, before);
    }

    @Test
    @DisplayName("중간 행의 저장이 DB 오류로 실패하면 거래 0건이고 업로드가 남는다")
    void failureInTheMiddleRollsEverythingBack() throws Exception {
        Member member = newMember();
        long food = foodOf(member);
        long uploadId = insertReady(member.id());
        Map<String, Object> before = row(uploadId);
        jdbc.execute("CREATE FUNCTION upload_save_test_reject() RETURNS trigger LANGUAGE plpgsql AS "
                + "'BEGIN RAISE EXCEPTION ''rejected by test''; END'");
        jdbc.execute("CREATE TRIGGER upload_save_test_reject BEFORE INSERT ON ledgers FOR EACH ROW "
                + "WHEN (NEW.user_id = " + member.id() + " AND NEW.amount = 777) "
                + "EXECUTE FUNCTION upload_save_test_reject()");

        int status = status(member, uploadId,
                body(item(food), with(item(food), "amount", "777"), item(food)));

        assertThat(status).isEqualTo(500);
        assertNothingSaved(member, uploadId, before);
        // 원인을 없애면 같은 업로드를 저장할 수 있다
        jdbc.execute("DROP FUNCTION upload_save_test_reject() CASCADE");
        assertThat(status(member, uploadId, body(item(food)))).isEqualTo(201);
    }

    @Test
    @DisplayName("(9) 1건과 1,000건 저장의 카테고리 조회는 똑같이 1번이다")
    void categoryLookupDoesNotGrowWithItems() throws Exception {
        assertThat(categorySelectsOfSaving(1)).isEqualTo(1);
        assertThat(categorySelectsOfSaving(1000)).isEqualTo(1);
    }

    private long categorySelectsOfSaving(int count) throws Exception {
        Member member = newMember();
        List<Long> categories = jdbc.queryForList(
                "SELECT id FROM categories WHERE user_id = ? AND type = 'EXPENSE' ORDER BY id",
                Long.class, member.id());
        long uploadId = insertReady(member.id());
        List<Map<String, String>> items = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            items.add(item(categories.get(i % categories.size())));
        }
        String request = body(items);
        UploadSqlRecorder.clear();

        assertThat(status(member, uploadId, request)).isEqualTo(201);

        return UploadSqlRecorder.categorySelects();
    }
}
