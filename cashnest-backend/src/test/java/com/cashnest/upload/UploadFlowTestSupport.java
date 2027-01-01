package com.cashnest.upload;

import static com.cashnest.upload.file.UploadFileFixtures.HEADER;
import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import com.cashnest.ai.client.AiCallException;
import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.client.AiFailureType;
import com.cashnest.ai.client.AiRequest;
import com.cashnest.upload.duplicate.DuplicateAnswer;
import com.cashnest.upload.extract.CategoryAnswer;
import com.cashnest.upload.extract.ColumnsAnswer;
import com.cashnest.upload.extract.ReceiptAnswer;
import com.cashnest.upload.extract.TextAnswer;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 접수 API부터 저장까지의 흐름 테스트 기반. AI는 멈출 수 있는 대역이다. 파일과 거래는 모두 가상 데이터다.
 */
@Import(UploadFlowTestSupport.FlowAiConfig.class)
abstract class UploadFlowTestSupport extends UploadTestSupport {

    protected static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    protected FlowAiClient ai;

    @BeforeEach
    void resetAi() {
        ai.reset();
    }

    // 상위 클래스의 정리보다 먼저 실행된다. 대역의 대기를 풀고, AI를 부른 작업이 끝날 때까지 기다린다
    @AfterEach
    void releaseAi() {
        ai.releaseAll();
        if (!ai.requests.isEmpty()) {
            drainQueue();
        }
    }

    // ---- API ----

    protected ResultActions upload(Member member, String fileName, byte[] content) throws Exception {
        return mockMvc.perform(multipart("/api/uploads")
                .file(new MockMultipartFile("file", fileName, MediaType.APPLICATION_OCTET_STREAM_VALUE, content))
                .cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN), member.access())
                .header("X-XSRF-TOKEN", CSRF_TOKEN));
    }

    /** 201을 확인하고 응답의 data를 돌려준다. */
    protected JsonNode accepted(Member member, String fileName, byte[] content) throws Exception {
        MvcResult result = upload(member, fileName, content).andReturn();
        assertThat(result.getResponse().getStatus()).as(text(result)).isEqualTo(201);
        return JSON.readTree(text(result)).path("data");
    }

    /** 상태와 code를 확인하고 details가 빈 배열인지 확인한다. */
    protected void rejected(ResultActions actions, int status, String code) throws Exception {
        MvcResult result = actions.andReturn();
        assertThat(result.getResponse().getStatus()).as(text(result)).isEqualTo(status);
        JsonNode body = JSON.readTree(text(result));
        assertThat(body.path("code").asString()).isEqualTo(code);
        assertThat(body.path("details").isArray()).isTrue();
        assertThat(body.path("details").size()).isZero();
    }

    protected JsonNode getData(Member member, String path) throws Exception {
        MvcResult result = mockMvc.perform(get(path).cookie(member.access())).andReturn();
        assertThat(result.getResponse().getStatus()).as(text(result)).isEqualTo(200);
        return JSON.readTree(text(result)).path("data");
    }

    /** 처리가 끝나 READY가 될 때까지 기다린 뒤 후보 조회의 data를 돌려준다. */
    protected JsonNode readyDetail(Member member, long uploadId) throws Exception {
        awaitStatus(uploadId, "READY");
        return getData(member, "/api/uploads/" + uploadId);
    }

    protected void cancelUpload(Member member, long uploadId) throws Exception {
        MvcResult result = mockMvc.perform(csrfPost("/api/uploads/" + uploadId + "/cancel")
                        .cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN), member.access()))
                .andReturn();
        assertThat(result.getResponse().getStatus()).as(text(result)).isEqualTo(204);
    }

    /** 후보를 그대로 저장 요청으로 보내고 201을 확인한다. */
    protected void saveAll(Member member, long uploadId, JsonNode candidates) throws Exception {
        List<String> items = new ArrayList<>();
        candidates.forEach(c -> items.add("{\"type\":" + quote(string(c, "type"))
                + ",\"categoryId\":" + c.path("categoryId").asLong()
                + ",\"amount\":" + c.path("amount").asLong()
                + ",\"ledgerDate\":" + quote(string(c, "ledgerDate"))
                + ",\"memo\":" + quote(string(c, "memo"))
                + ",\"paymentMethod\":" + quote(string(c, "paymentMethod")) + "}"));
        MvcResult result = mockMvc.perform(csrfPost("/api/uploads/" + uploadId + "/ledgers")
                        .cookie(member.access())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[" + String.join(",", items) + "]}"))
                .andReturn();
        assertThat(result.getResponse().getStatus()).as(text(result)).isEqualTo(201);
    }

    protected static String string(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isNull() || value.isMissingNode() ? null : value.asString();
    }

    protected static String text(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    // ---- 파일 ----

    /** 머리글과 주어진 줄의 템플릿 CSV. */
    protected static byte[] templateCsvOf(String... rows) {
        return utf8(HEADER + "\n" + String.join("\n", rows) + "\n");
    }

    protected static String expenseRow(long amount, String categoryName, String memo) {
        return "2026-12-01,지출," + amount + "," + categoryName + "," + memo + ",카드";
    }

    /** 다른 양식의 CSV. 열은 A=날짜, B=금액, C=가게 이름이다. */
    protected static byte[] otherCsv() {
        return utf8("이용일,이용금액,가맹점\n2026-12-01,12000,행복식당\n");
    }

    // ---- 데이터 ----

    protected long categoryId(Member member, String type, String name) {
        return jdbc.queryForObject("SELECT id FROM categories WHERE user_id = ? AND type = ? AND name = ?",
                Long.class, member.id(), type, name);
    }

    protected void insertLedger(Member member, long amount, String memo) {
        jdbc.update("""
                INSERT INTO ledgers (user_id, category_id, type, amount, ledger_date, memo, created_at, updated_at)
                VALUES (?, ?, 'EXPENSE', ?, DATE '2026-12-01', ?, now(), now())
                """, member.id(), categoryId(member, "EXPENSE", "식비"), amount, memo);
    }

    protected int ledgerCount(Member member) {
        return jdbc.queryForObject("SELECT count(*) FROM ledgers WHERE user_id = ?", Integer.class, member.id());
    }

    /** 내 거래와 비슷한 행 하나가 있는 템플릿. 중복 확인 AI 요청에는 {@code marker}가 들어간다. */
    protected byte[] pairedCsv(Member member, String marker) {
        insertLedger(member, 12000, marker);
        return templateCsvOf(expenseRow(12000, "식비", marker + " 점심"));
    }

    /** 내 거래와 비슷한 행이 {@code count}개인 템플릿. AI는 10쌍마다 한 번, 최대 네 번 부른다. */
    protected byte[] manyPairsCsv(Member member, int count) {
        List<String> rows = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            insertLedger(member, 1000 + i, "가상 거래 " + i);
            rows.add(expenseRow(1000 + i, "식비", "가상 구매 " + i));
        }
        return templateCsvOf(rows.toArray(String[]::new));
    }

    /** AI 호출이 {@code count}번이 될 때까지 기다린다. */
    protected void awaitAiCalls(int count) {
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (ai.requests.size() < count && System.nanoTime() < deadline) {
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
        }
        assertThat(ai.requests).hasSize(count);
    }

    /** 요청을 저장하고 결과 타입에 맞는 가상 답을 준다. 멈추게 하거나 타입별로 실패하게 할 수 있다. */
    static final class FlowAiClient implements AiClient {

        final List<AiRequest<?>> requests = new CopyOnWriteArrayList<>();
        private final Set<Class<?>> failing = ConcurrentHashMap.newKeySet();
        private volatile Semaphore gate;
        private volatile int failingCall;
        volatile boolean notTransaction;
        volatile String memo = "행복식당";
        volatile String reason = "같은 날 같은 금액입니다.";
        volatile String typeRule = "ALL_EXPENSE";
        /** null이 아니면 열 질문에 이 답을 준다. */
        volatile ColumnsAnswer columns;

        void reset() {
            columns = null;
            requests.clear();
            failing.clear();
            gate = null;
            failingCall = 0;
            notTransaction = false;
            memo = "행복식당";
            reason = "같은 날 같은 금액입니다.";
            typeRule = "ALL_EXPENSE";
        }

        /** 이후의 호출은 releaseOne을 부를 때까지 답하지 않는다. */
        void hold() {
            gate = new Semaphore(0);
        }

        void releaseOne() {
            gate.release();
        }

        void releaseAll() {
            Semaphore current = gate;
            if (current != null) {
                current.release(1000);
            }
        }

        void fail(Class<?> resultType) {
            failing.add(resultType);
        }

        /** 1부터 센 그 번째 호출만 실패한다. */
        void failCall(int number) {
            failingCall = number;
        }

        @Override
        public <T> T call(AiRequest<T> request) {
            Semaphore current = gate;
            requests.add(request);
            if (current != null) {
                waitFor(current);
            }
            Class<T> type = request.resultType();
            if (failing.contains(type) || requests.size() == failingCall) {
                throw new AiCallException(AiFailureType.TIMEOUT);
            }
            return type.cast(answer(request));
        }

        private static void waitFor(Semaphore semaphore) {
            try {
                if (!semaphore.tryAcquire(20, TimeUnit.SECONDS)) {
                    throw new AiCallException(AiFailureType.TIMEOUT);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("interrupted");
            }
        }

        private Object answer(AiRequest<?> request) {
            Class<?> type = request.resultType();
            if (type == ReceiptAnswer.class) {
                return new ReceiptAnswer("2026-12-01", "12000", "EXPENSE", "식비", memo, "카드");
            }
            if (type == ColumnsAnswer.class) {
                return columns != null ? columns
                        : new ColumnsAnswer(1, "A", "B", null, "C", null, typeRule, null, null, null, null, null);
            }
            JsonNode input = JSON.readTree(request.userText());
            if (type == TextAnswer.class) {
                List<TextAnswer.Line> lines = new ArrayList<>();
                input.path("lines").forEach(line -> lines.add(new TextAnswer.Line(line.path("line").asInt(),
                        !notTransaction, "2026-12-01", "12000", "EXPENSE", "식비", memo, null)));
                return new TextAnswer(lines);
            }
            if (type == CategoryAnswer.class) {
                List<CategoryAnswer.Choice> choices = new ArrayList<>();
                input.path("merchants").forEach(merchant ->
                        choices.add(new CategoryAnswer.Choice(merchant.path("number").asInt(), "식비")));
                return new CategoryAnswer(choices);
            }
            List<DuplicateAnswer.PairAnswer> answers = new ArrayList<>();
            input.path("pairs").forEach(pair ->
                    answers.add(new DuplicateAnswer.PairAnswer(pair.path("pair").asInt(), true, reason)));
            return new DuplicateAnswer(answers);
        }
    }

    @TestConfiguration
    static class FlowAiConfig {

        @Bean
        @Primary
        FlowAiClient flowAiClient() {
            return new FlowAiClient();
        }
    }
}
