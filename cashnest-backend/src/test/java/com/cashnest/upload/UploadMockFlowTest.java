package com.cashnest.upload;

import static com.cashnest.upload.file.UploadFileFixtures.HEADER;
import static com.cashnest.upload.file.UploadFileFixtures.encode;
import static com.cashnest.upload.file.UploadFileFixtures.quadrants;
import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import com.cashnest.support.ApiTestSupport;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

/**
 * 기본 설정({@code provider=mock})에서 AI가 필요한 모든 입력이 READY가 되는지 확인한다. 모의 예시의 열 뜻은
 * 머리글 1행, A=날짜, B=금액, C=가게 이름이다.
 */
class UploadMockFlowTest extends ApiTestSupport {

    private final List<Long> users = new ArrayList<>();

    @AfterEach
    void deleteUploads() {
        users.forEach(id -> jdbc.update("DELETE FROM uploads WHERE user_id = ?", id));
    }

    /** 추출(PA5) 구현 전에도 접수 연결만 있으면 통과할 수 있다. 구현 뒤에는 모의 예시가 있어야 통과한다. */
    @Test
    void photoBecomesReadyWithMockAi() throws Exception {
        assertReady(signUp(), "receipt.jpg", encode(quadrants(320, 160), "jpg"));
    }

    @Test
    void textBecomesReadyWithMockAi() throws Exception {
        assertReady(signUp(), "memo.txt", utf8("12월 1일 행복식당 12000원\n12월 2일 가상카페 4500원\n"));
    }

    @Test
    void otherSpreadsheetBecomesReadyWithMockAi() throws Exception {
        assertReady(signUp(), "card.csv", utf8("이용일,이용금액,가맹점\n2026-12-01,12000,행복식당\n"));
    }

    @Test
    void templateWithPairsBecomesReadyAndCheckedWithMockAi() throws Exception {
        Session session = signUp();
        jdbc.update("""
                INSERT INTO ledgers (user_id, category_id, type, amount, ledger_date, memo, created_at, updated_at)
                SELECT ?, id, 'EXPENSE', 12000, DATE '2026-12-01', '행복식당', now(), now()
                FROM categories WHERE user_id = ? AND type = 'EXPENSE' AND name = '식비'
                """, session.userId(), session.userId());

        long id = assertReady(session, "t.csv", utf8(HEADER + "\n2026-12-01,지출,12000,식비,행복식당 점심,카드\n"));

        assertThat(jdbc.queryForObject("SELECT duplicate_check FROM uploads WHERE id = ?", String.class, id))
                .isEqualTo("DONE");
    }

    private record Session(long userId, Cookie access) {
    }

    private Session signUp() throws Exception {
        String email = uniqueEmail();
        long id = signupAndGetId(email);
        users.add(id);
        return new Session(id, cookieOf(loginOk(email), "access_token"));
    }

    private long assertReady(Session session, String fileName, byte[] content) throws Exception {
        MvcResult result = mockMvc.perform(multipart("/api/uploads")
                        .file(new MockMultipartFile("file", fileName, "application/octet-stream", content))
                        .cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN), session.access())
                        .header("X-XSRF-TOKEN", CSRF_TOKEN))
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(result.getResponse().getStatus()).as(body).isEqualTo(201);
        long id = ((Number) JsonPath.read(body, "$.data.id")).longValue();

        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        String status = statusOf(id);
        while (("QUEUED".equals(status) || "PROCESSING".equals(status)) && System.nanoTime() < deadline) {
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
            status = statusOf(id);
        }
        assertThat(status).isEqualTo("READY");
        return id;
    }

    private String statusOf(long uploadId) {
        return jdbc.queryForObject("SELECT status FROM uploads WHERE id = ?", String.class, uploadId);
    }
}
