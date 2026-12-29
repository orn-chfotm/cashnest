package com.cashnest.upload.extract;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.client.AiRequest;
import com.cashnest.category.domain.CategoryType;
import com.cashnest.support.ApiTestSupport;
import com.cashnest.upload.domain.CandidateError;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.file.SheetRow;
import com.cashnest.upload.file.SpreadsheetContent;
import com.cashnest.upload.file.TextContent;
import com.cashnest.upload.file.TextLine;
import com.cashnest.upload.file.UploadContent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 추출 테스트의 기반. 실제 DB와 AI 대역을 쓴다. AI에 보내는 {@code userText}는 JSON이며 형식은 다음과 같다.
 * <ul>
 * <li>사진: {@code {"categories":{"EXPENSE":[이름],"INCOME":[이름]}}}</li>
 * <li>텍스트: {@code {"categories":{...},"lines":[{"line":줄 번호,"text":"..."}]}}</li>
 * <li>다른 양식의 열 뜻: {@code {"rows":[{"row":행 번호,"cells":["A=값","B=값"]}]}}</li>
 * <li>다른 양식의 카테고리: {@code {"categories":{...},"merchants":[{"number":번호,"type":"EXPENSE","name":"..."}]}}</li>
 * </ul>
 */
@Import(ExtractorTestSupport.FakeAiConfig.class)
abstract class ExtractorTestSupport extends ApiTestSupport {

    protected static final CategoryType EXPENSE = CategoryType.EXPENSE;
    protected static final CategoryType INCOME = CategoryType.INCOME;
    protected static final JsonMapper JSON = JsonMapper.builder().build();

    protected static final String NO_DATE = "거래일을 입력해주세요.";
    protected static final String NO_AMOUNT = "금액을 입력해주세요.";
    protected static final String DATE_RANGE = "거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다.";
    protected static final String AMOUNT_TOO_SMALL = "금액은 0원보다 커야 합니다.";
    protected static final String AMOUNT_TOO_LARGE = "금액은 100억 원 이하로 입력해주세요.";
    protected static final String MEMO_TOO_LONG = "메모는 200자 이하로 입력해주세요.";
    protected static final String PAYMENT_TOO_LONG = "결제수단은 30자 이하로 입력해주세요.";

    @Autowired
    protected CandidateExtractor extractor;

    @Autowired
    protected FakeAiClient ai;

    protected String email;
    protected long userId;

    @BeforeEach
    void setUpMember() throws Exception {
        ai.reset();
        email = uniqueEmail();
        userId = signupAndGetId(email);
    }

    // ---- 추출 실행 ----

    protected Extraction extract(UploadContent content) {
        return extractor.extract(userId, content, () -> true);
    }

    protected List<UploadCandidate> candidates(UploadContent content) {
        Extraction extraction = extract(content);
        assertThat(extraction).isInstanceOf(Extraction.Extracted.class);
        return ((Extraction.Extracted) extraction).candidates();
    }

    protected static UploadCandidate row(List<UploadCandidate> candidates, int rowNumber) {
        return candidates.stream().filter(c -> c.rowNumber() == rowNumber).findFirst()
                .orElseThrow(() -> new AssertionError("행 " + rowNumber + "의 후보가 없다"));
    }

    protected static CandidateError error(String field, String reason) {
        return new CandidateError(field, reason);
    }

    // ---- 입력 ----

    protected static SheetRow sheetRow(int rowNumber, String... cells) {
        return new SheetRow(rowNumber, Arrays.asList(cells));
    }

    protected static SpreadsheetContent sheet(SheetRow... rows) {
        return new SpreadsheetContent(List.of(rows));
    }

    /** 1번 줄부터 {@code count}줄. */
    protected static TextContent textLines(int count) {
        return new TextContent(IntStream.rangeClosed(1, count)
                .mapToObj(i -> new TextLine(i, "가상 구매 " + i)).toList());
    }

    protected static TextContent text(TextLine... lines) {
        return new TextContent(List.of(lines));
    }

    // ---- 카테고리 ----

    protected long addCategory(long owner, CategoryType type, String name, int sortOrder) {
        return jdbc.queryForObject("""
                INSERT INTO categories (user_id, type, name, color, icon, sort_order, created_at, updated_at)
                VALUES (?, ?, ?, '#000000', 'TAG', ?, now(), now()) RETURNING id
                """, Long.class, owner, type.name(), name, sortOrder);
    }

    /** id가 다른 값과 우연히 겹치지 않는 카테고리를 만든다. */
    protected long addCategoryWithRecognizableId(long owner, CategoryType type, String name) {
        long id = ThreadLocalRandom.current().nextLong(7_000_000_000L, 8_000_000_000L);
        jdbc.update("""
                INSERT INTO categories (id, user_id, type, name, color, icon, sort_order, created_at, updated_at)
                VALUES (?, ?, ?, ?, '#000000', 'TAG', 500, now(), now())
                """, id, owner, type.name(), name);
        return id;
    }

    // ---- 요청 살펴보기 ----

    protected static JsonNode body(AiRequest<?> request) {
        return JSON.readTree(request.userText());
    }

    protected static List<String> strings(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(node -> values.add(node.asString()));
        return values;
    }

    /** JSON 안의 모든 문자열 값. */
    protected static List<String> allStrings(JsonNode node) {
        List<String> values = new ArrayList<>();
        if (node.isString()) {
            values.add(node.asString());
        }
        node.forEach(child -> values.addAll(allStrings(child)));
        return values;
    }

    /** 숫자 값을 가진 속성 이름. 구조를 나타내는 번호 말고는 숫자가 없어야 한다. */
    protected static List<String> numericProperties(JsonNode node) {
        List<String> names = new ArrayList<>();
        if (node.isObject()) {
            node.propertyNames().forEach(name -> {
                if (node.get(name).isNumber()) {
                    names.add(name);
                }
            });
        }
        node.forEach(child -> names.addAll(numericProperties(child)));
        return names;
    }

    /**
     * 요청을 저장하고, 결과 타입마다 테스트가 정한 대로 답하는 대역. 정하지 않으면 아무 값도 읽지 못한 답을 준다.
     */
    static final class FakeAiClient implements AiClient {

        final List<AiRequest<?>> requests = new CopyOnWriteArrayList<>();
        final List<Boolean> transactionActive = new CopyOnWriteArrayList<>();

        private Function<AiRequest<?>, Object> receipt;
        private Function<AiRequest<?>, Object> text;
        private Function<AiRequest<?>, Object> columns;
        private Function<AiRequest<?>, Object> category;
        private int failingCall;
        private RuntimeException failure;

        /** {@code call}번째(1부터) 호출에서 예외를 던진다. */
        void failAt(int call, RuntimeException exception) {
            failingCall = call;
            failure = exception;
        }

        void reset() {
            requests.clear();
            transactionActive.clear();
            failingCall = 0;
            receipt = request -> new ReceiptAnswer(null, null, null, null, null, null);
            text = request -> new TextAnswer(List.of());
            columns = request -> new ColumnsAnswer(null, null, null, null, null, null, null, null, null, null, null,
                    null);
            category = request -> new CategoryAnswer(List.of());
        }

        void receipt(ReceiptAnswer answer) {
            receipt = request -> answer;
        }

        void text(Function<AiRequest<?>, TextAnswer> answer) {
            text = answer::apply;
        }

        void columns(ColumnsAnswer answer) {
            columns = request -> answer;
        }

        void category(Function<AiRequest<?>, CategoryAnswer> answer) {
            category = answer::apply;
        }

        @Override
        public <T> T call(AiRequest<T> request) {
            requests.add(request);
            transactionActive.add(TransactionSynchronizationManager.isActualTransactionActive());
            if (requests.size() == failingCall) {
                throw failure;
            }
            Class<T> type = request.resultType();
            Function<AiRequest<?>, Object> answer = type == ReceiptAnswer.class ? receipt
                    : type == TextAnswer.class ? text : type == ColumnsAnswer.class ? columns : category;
            return type.cast(answer.apply(request));
        }
    }

    @TestConfiguration
    static class FakeAiConfig {

        @Bean
        @Primary
        FakeAiClient extractFakeAiClient() {
            return new FakeAiClient();
        }
    }
}
