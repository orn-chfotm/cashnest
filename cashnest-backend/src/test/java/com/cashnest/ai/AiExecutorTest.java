package com.cashnest.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.ai.client.AiCallException;
import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.client.AiFailureType;
import com.cashnest.ai.client.AiRequest;
import com.cashnest.ai.client.mock.MockAiClient;
import com.cashnest.ai.code.AiExceptionCode;
import com.cashnest.ai.domain.AiFeature;
import com.cashnest.ai.service.AiExecutor;
import com.cashnest.global.error.code.SystemExceptionCode;
import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.global.error.handler.GlobalExceptionHandler;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Controller;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/** 실행기: 차감, 작업, 실패 시 취소. 사용량은 실제 DB의 used_count로 확인한다. */
@ExtendWith(OutputCaptureExtension.class)
class AiExecutorTest extends AiTestSupport {

    private static final String TODAY = "2026-12-27";
    private static final String PROMPT_SECRET = "PROMPT-SECRET-41ac";
    private static final String RESPONSE_SECRET = "RESPONSE-SECRET-77be";
    private static final String ERROR_SECRET = "ERROR-SECRET-90df";

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private ApplicationContext applicationContext;

    private final FakeAiClient client = new FakeAiClient();

    private AiExecutor executor;

    private long userId;

    @BeforeEach
    void setUpExecutor() throws Exception {
        executor = new AiExecutor(aiUsageService, client);
        userId = newUserId();
    }

    private static AiRequest<String> request() {
        return new AiRequest<>(AiFeature.CHAT, "system " + PROMPT_SECRET, "user " + PROMPT_SECRET, List.of(),
                String.class);
    }

    private <T> T execute(Function<AiClient, T> work) {
        return executor.execute(userId, AiFeature.CHAT, work);
    }

    private List<String> chatUsage(int usedCount) {
        return List.of("CHAT|" + TODAY + "|" + usedCount);
    }

    private static void assertUnavailable(Throwable error) {
        assertThat(error).isInstanceOfSatisfying(ApplicationException.class,
                e -> assertThat(e.getExceptionCode()).isEqualTo(AiExceptionCode.AI_UNAVAILABLE));
    }

    private static List<String> linesContaining(CapturedOutput output, String text) {
        return output.getAll().lines().filter(line -> line.contains(text)).toList();
    }

    private static void assertSingleCallLog(CapturedOutput output, String result) {
        List<String> lines = linesContaining(output, "ai call ");
        assertThat(lines).hasSize(1);
        String line = lines.get(0);
        assertThat(line).contains(" INFO ");
        assertThat(line.substring(line.indexOf("ai call ")))
                .matches("ai call feature=CHAT result=" + result + " elapsedMs=\\d+");
    }

    private static void assertNoSecrets(CapturedOutput output) {
        assertThat(output.getAll()).doesNotContain(PROMPT_SECRET, RESPONSE_SECRET, ERROR_SECRET);
    }

    @Test
    void failureTypesAreExactlySeven() {
        assertThat(AiFailureType.values()).extracting(Enum::name).containsExactly("TIMEOUT", "PROVIDER_ERROR",
                "CONTEXT_EXCEEDED", "TRUNCATED", "FILTERED", "INVALID_FORMAT", "EMPTY");
    }

    @Test
    void fullContextHasOneMockAiClientAndTheExecutor() {
        assertThat(applicationContext.getBeansOfType(AiClient.class).values())
                .singleElement()
                .isInstanceOf(MockAiClient.class);
        assertThat(applicationContext.getBeansOfType(AiExecutor.class)).hasSize(1);
    }

    @Test
    void successChargesExactlyOnceAndReturnsTheResult(CapturedOutput output) {
        client.answer(RESPONSE_SECRET);

        String result = execute(ai -> ai.call(request()));

        assertThat(result).isEqualTo(RESPONSE_SECRET);
        assertThat(usageRows(userId)).isEqualTo(chatUsage(1));
        assertSingleCallLog(output, "SUCCESS");
        assertNoSecrets(output);
    }

    @Test
    void twoAiCallsInOneWorkAreChargedOnce() {
        client.answer("first");
        client.answer("second");

        String result = execute(ai -> ai.call(request()) + "+" + ai.call(request()));

        assertThat(result).isEqualTo("first+second");
        assertThat(usageRows(userId)).isEqualTo(chatUsage(1));
    }

    @Test
    void limitReachedDoesNotRunTheWork(CapturedOutput output) {
        insertUsage(userId, AiFeature.CHAT, TODAY, 30);
        AtomicInteger runs = new AtomicInteger();

        assertLimitExceeded(() -> execute(ai -> runs.incrementAndGet()));

        assertThat(runs).hasValue(0);
        assertThat(usageRows(userId)).isEqualTo(chatUsage(30));
        assertSingleCallLog(output, "LIMIT_EXCEEDED");
    }

    @ParameterizedTest
    @EnumSource(AiFailureType.class)
    void everyAiFailureBecomesUnavailableAndIsNotCounted(AiFailureType type, CapturedOutput output) {
        insertUsage(userId, AiFeature.CHAT, TODAY, 3);
        client.fail(type);
        AtomicInteger usedDuringWork = new AtomicInteger();

        assertThatThrownBy(() -> execute(ai -> {
            usedDuringWork.set(usedCount());
            return ai.call(request());
        })).satisfies(AiExecutorTest::assertUnavailable);

        assertThat(usedDuringWork).hasValue(4);
        assertThat(usageRows(userId)).isEqualTo(chatUsage(3));
        assertSingleCallLog(output, type.name());
        assertNoSecrets(output);
    }

    @Test
    void failureOfTheSecondAiCallCancelsTheCharge() {
        insertUsage(userId, AiFeature.CHAT, TODAY, 3);
        client.answer(RESPONSE_SECRET);
        client.fail(AiFailureType.TIMEOUT);

        assertThatThrownBy(() -> execute(ai -> ai.call(request()) + ai.call(request())))
                .satisfies(AiExecutorTest::assertUnavailable);

        assertThat(usageRows(userId)).isEqualTo(chatUsage(3));
    }

    @Test
    @DisplayName("§7 (11) 저장 단계의 RuntimeException은 취소되고 같은 인스턴스가 나간다")
    void runtimeExceptionAfterTheAiCallIsRethrownAsIsAndNotCounted(CapturedOutput output) {
        insertUsage(userId, AiFeature.CHAT, TODAY, 3);
        client.answer(RESPONSE_SECRET);
        IllegalStateException failure = new IllegalStateException(ERROR_SECRET);
        AtomicInteger usedDuringWork = new AtomicInteger();

        assertThatThrownBy(() -> execute(ai -> {
            ai.call(request());
            usedDuringWork.set(usedCount());
            throw failure;
        })).isSameAs(failure);

        assertThat(usedDuringWork).hasValue(4);
        assertThat(usageRows(userId)).isEqualTo(chatUsage(3));
        assertSingleCallLog(output, "WORK_FAILED");
        assertNoSecrets(output);
    }

    @Test
    @DisplayName("§7 (11) Error도 취소되고 같은 인스턴스가 나간다")
    void errorIsRethrownAsIsAndNotCounted() {
        insertUsage(userId, AiFeature.CHAT, TODAY, 3);
        Error failure = new Error(ERROR_SECRET);
        AtomicInteger usedDuringWork = new AtomicInteger();

        assertThatThrownBy(() -> execute(ai -> {
            usedDuringWork.set(usedCount());
            throw failure;
        })).isSameAs(failure);

        assertThat(usedDuringWork).hasValue(4);
        assertThat(usageRows(userId)).isEqualTo(chatUsage(3));
    }

    @Test
    @DisplayName("§7 (11) ApplicationException은 코드가 그대로이고 취소된다")
    void applicationExceptionKeepsItsCodeAndIsNotCounted() {
        insertUsage(userId, AiFeature.CHAT, TODAY, 3);
        ApplicationException failure = new ApplicationException(SystemExceptionCode.NOT_FOUND);

        assertThatThrownBy(() -> execute(ai -> {
            throw failure;
        })).isSameAs(failure);

        assertThat(failure.getExceptionCode()).isEqualTo(SystemExceptionCode.NOT_FOUND);
        assertThat(usageRows(userId)).isEqualTo(chatUsage(3));
    }

    @Test
    @DisplayName("§7 (12) 취소가 실패해도 AI 실패는 503 코드이고 ERROR 한 줄만 남는다")
    void cancelFailureKeepsTheAiFailureResponse(CapturedOutput output) {
        doThrow(new IllegalStateException(ERROR_SECRET)).when(writerSpy).decrement(any());
        client.fail(AiFailureType.PROVIDER_ERROR);

        assertThatThrownBy(() -> execute(ai -> ai.call(request()))).satisfies(AiExecutorTest::assertUnavailable);

        assertThat(usageRows(userId)).isEqualTo(chatUsage(1));
        assertCancelFailureLog(output);
        assertSingleCallLog(output, "PROVIDER_ERROR");
    }

    @Test
    @DisplayName("§7 (12) 취소가 실패해도 원래 예외가 그대로 나간다")
    void cancelFailureKeepsTheOriginalException(CapturedOutput output) {
        doThrow(new IllegalStateException(ERROR_SECRET)).when(writerSpy).decrement(any());
        UnsupportedOperationException failure = new UnsupportedOperationException(ERROR_SECRET);

        assertThatThrownBy(() -> execute(ai -> {
            throw failure;
        })).isSameAs(failure);

        assertCancelFailureLog(output);
        assertSingleCallLog(output, "WORK_FAILED");
    }

    private static void assertCancelFailureLog(CapturedOutput output) {
        List<String> errors = linesContaining(output, " ERROR ");
        assertThat(errors).hasSize(1);
        String message = errors.get(0).substring(errors.get(0).indexOf(" : ") + 3);
        // 메시지에 숫자가 없으면 회원 id도 없다
        assertThat(message).contains("CHAT", "IllegalStateException").doesNotContainPattern("\\d");
        assertNoSecrets(output);
        assertThat(output.getAll()).doesNotContain("\tat com.cashnest");
    }

    @Test
    @DisplayName("§7 (13) 남은 횟수 1에서 실패한 뒤 다시 보내면 성공하고 그 뒤에는 429다")
    void retryAfterFailureSucceedsThenTheLimitApplies() {
        insertUsage(userId, AiFeature.CHAT, TODAY, 29);
        client.fail(AiFailureType.EMPTY);
        client.answer("ok");

        assertThatThrownBy(() -> execute(ai -> ai.call(request()))).satisfies(AiExecutorTest::assertUnavailable);
        String result = execute(ai -> ai.call(request()));

        assertThat(result).isEqualTo("ok");
        assertThat(usageRows(userId)).isEqualTo(chatUsage(30));
        assertLimitExceeded(() -> execute(ai -> ai.call(request())));
        assertThat(usageRows(userId)).isEqualTo(chatUsage(30));
    }

    @Test
    void failureAfterMidnightCancelsOnTheChargedDay() {
        insertUsage(userId, AiFeature.CHAT, TODAY, 3);
        at("2026-12-27T23:59:59+09:00");
        AtomicInteger usedDuringWork = new AtomicInteger();

        assertThatThrownBy(() -> execute(ai -> {
            usedDuringWork.set(usedCount());
            at("2026-12-28T00:00:01+09:00");
            throw new AiCallException(AiFailureType.TIMEOUT);
        })).satisfies(AiExecutorTest::assertUnavailable);

        assertThat(usedDuringWork).hasValue(4);
        assertThat(usageRows(userId)).isEqualTo(chatUsage(3));
    }

    @Test
    @DisplayName("§7 (9) 바깥 트랜잭션이 롤백돼도 차감은 남는다")
    void chargeCommitsIndependentlyOfTheOuterTransaction() {
        new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
            execute(ai -> "done");
            tx.setRollbackOnly();
        });

        assertThat(usageRows(userId)).isEqualTo(chatUsage(1));
    }

    @Test
    @DisplayName("§7 (9) 바깥 트랜잭션이 롤백돼도 취소는 남는다")
    void cancelCommitsIndependentlyOfTheOuterTransaction() {
        insertUsage(userId, AiFeature.CHAT, TODAY, 3);
        AtomicInteger usedDuringWork = new AtomicInteger();

        new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
            assertThatThrownBy(() -> execute(ai -> {
                usedDuringWork.set(usedCount());
                throw new IllegalStateException(ERROR_SECRET);
            })).isInstanceOf(IllegalStateException.class);
            tx.setRollbackOnly();
        });

        assertThat(usedDuringWork).hasValue(4);
        assertThat(usageRows(userId)).isEqualTo(chatUsage(3));
    }

    @Test
    void limitExceededResponse() throws Exception {
        insertUsage(userId, AiFeature.CHAT, TODAY, 30);

        probe(ai -> "done").perform(post("/test/ai"))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().json("""
                        {"code":"AI_USAGE_LIMIT_EXCEEDED","message":"AI 사용 한도를 초과했습니다.","details":[]}""",
                        JsonCompareMode.STRICT));
    }

    @Test
    void aiFailureResponse() throws Exception {
        client.fail(AiFailureType.CONTEXT_EXCEEDED);

        probe(ai -> ai.call(request())).perform(post("/test/ai"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().json("""
                        {"code":"AI_UNAVAILABLE","message":"AI 응답을 받지 못했습니다. 잠시 후 다시 시도해주세요.","details":[]}""",
                        JsonCompareMode.STRICT));

        assertThat(usageRows(userId)).isEqualTo(chatUsage(0));
    }

    @Test
    void saveFailureResponseIsInternalError() throws Exception {
        probe(ai -> {
            throw new IllegalStateException(ERROR_SECRET);
        }).perform(post("/test/ai"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().json("""
                        {"code":"INTERNAL_ERROR","message":"일시적인 오류가 발생했습니다. 잠시 후 다시 시도해주세요.","details":[]}""",
                        JsonCompareMode.STRICT));

        assertThat(usageRows(userId)).isEqualTo(chatUsage(0));
    }

    private int usedCount() {
        return jdbc.queryForObject("SELECT used_count FROM ai_usages WHERE user_id = ?", Integer.class, userId);
    }

    private MockMvc probe(Function<AiClient, String> work) {
        return MockMvcBuilders.standaloneSetup(new ProbeController(() -> execute(work)))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    /** MockMvc가 handler로 인식하도록 {@code @Controller}를 붙인 시험용 controller. 테스트 클래스의 중첩 클래스라 component scan에서 제외된다. */
    @Controller
    @ResponseBody
    static class ProbeController {

        private final java.util.function.Supplier<String> action;

        ProbeController(java.util.function.Supplier<String> action) {
            this.action = action;
        }

        @PostMapping("/test/ai")
        public String run() {
            return action.get();
        }
    }

    /** 정해 둔 순서대로 결과를 돌려주거나 실패하는 대역. */
    private static final class FakeAiClient implements AiClient {

        private final Queue<Object> answers = new ArrayDeque<>();

        void answer(Object result) {
            answers.add(result);
        }

        void fail(AiFailureType type) {
            answers.add(new AiCallException(type));
        }

        @Override
        public <T> T call(AiRequest<T> request) {
            Object answer = answers.remove();
            if (answer instanceof AiCallException failure) {
                throw failure;
            }
            return request.resultType().cast(answer);
        }
    }
}
