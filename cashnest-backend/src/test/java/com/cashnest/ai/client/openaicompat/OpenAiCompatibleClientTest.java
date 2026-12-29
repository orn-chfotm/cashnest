package com.cashnest.ai.client.openaicompat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.cashnest.ai.client.AiCallException;
import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.client.AiFailureType;
import com.cashnest.ai.client.AiImage;
import com.cashnest.ai.client.AiRequest;
import com.cashnest.ai.client.api.OpenAiClientConfig;
import com.cashnest.ai.client.local.OllamaClientConfig;
import com.cashnest.ai.domain.AiFeature;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** OpenAI 형식 호출 코드를 OpenAI·Ollama 설정으로 로컬 가짜 HTTP 서버에 확인한다. Bean은 방식별 Config로 만든다. */
@ExtendWith(OutputCaptureExtension.class)
class OpenAiCompatibleClientTest {

    private static final String KEY = "sk-test-FAKE-KEY-9d1c";
    private static final String SYSTEM_PROMPT = "SYSTEM-PROMPT-SECRET-2b7e";
    private static final String USER_TEXT = "USER-TEXT-SECRET-5c1a";
    private static final String RESPONSE_SECRET = "RESPONSE-SECRET-77be";
    private static final String PROVIDER_SECRET = "PROVIDER-SECRET-e3f0";
    private static final byte[] IMAGE_BYTES = {1, 2, 3, 4};
    private static final String IMAGE_BASE64 = "AQIDBA==";
    /** 선택하지 않은 방식의 주소. 요청이 잘못 가도 밖으로 나가지 않는다. */
    private static final String UNUSED_URL = "http://127.0.0.1:1/v1";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    record ScanResult(String title, List<String> items) {
    }

    /** 확인할 방식과 그 방식에서 기대하는 값. */
    private enum Setting {
        OPENAI("openai", "Bearer " + KEY, "test-text-model", "test-vision-model"),
        OLLAMA("ollama", "Bearer ollama", "test-ollama-text-model", "test-ollama-vision-model");

        private final String provider;
        private final String authorization;
        private final String textModel;
        private final String visionModel;

        Setting(String provider, String authorization, String textModel, String visionModel) {
            this.provider = provider;
            this.authorization = authorization;
            this.textModel = textModel;
            this.visionModel = visionModel;
        }
    }

    /** 가짜 서버의 응답 방식. */
    private enum Delay {
        NONE,
        BEFORE_HEADERS,
        AFTER_HEADERS
    }

    private record Reply(int status, String body, Delay delay) {
    }

    private record RecordedRequest(String method, String path, String authorization, String body,
                                   List<String> authorizations, String headers) {
    }

    private static final String REDIRECT_PATH = "/v1/redirected";

    private final List<RecordedRequest> requests = new CopyOnWriteArrayList<>();
    private final List<Integer> clientPorts = new CopyOnWriteArrayList<>();
    private final CountDownLatch release = new CountDownLatch(1);

    private volatile Reply reply = ok(completion("stop", "{\"title\":\"t\",\"items\":[]}"));

    private HttpServer server;
    private ExecutorService serverThreads;
    private String baseUrl;

    @BeforeEach
    void startServer() throws IOException {
        // 운영과 같은 INFO 수준에서 로그 노출을 확인한다
        LoggingSystem.get(getClass().getClassLoader()).setLogLevel(LoggingSystem.ROOT_LOGGER_NAME, LogLevel.INFO);
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        serverThreads = Executors.newCachedThreadPool();
        server.setExecutor(serverThreads);
        server.createContext("/", exchange -> {
            record(exchange);
            Reply current = reply;
            byte[] body = current.body().getBytes(StandardCharsets.UTF_8);
            if (current.delay() == Delay.BEFORE_HEADERS) {
                awaitRelease();
            }
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(current.status(), body.length);
            OutputStream out = exchange.getResponseBody();
            if (current.delay() == Delay.AFTER_HEADERS) {
                out.write(body, 0, 1);
                out.flush();
                awaitRelease();
                out.write(body, 1, body.length - 1);
            } else {
                out.write(body);
            }
            exchange.close();
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
    }

    @AfterEach
    void stopServer() {
        release.countDown();
        server.stop(0);
        serverThreads.shutdownNow();
    }

    /** 요청 본문을 끝까지 읽어 요청과 연결의 원격 포트를 남긴다. */
    private void record(HttpExchange exchange) throws IOException {
        clientPorts.add(exchange.getRemoteAddress().getPort());
        requests.add(new RecordedRequest(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
                exchange.getRequestHeaders().getFirst("Authorization"),
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8),
                List.copyOf(exchange.getRequestHeaders().getOrDefault("Authorization", List.of())),
                exchange.getRequestHeaders().entrySet().toString()));
    }

    /** {@code order}번째(1부터) 요청만 {@code special}로 처리하고 나머지에는 정상 200을 돌려준다. */
    private void handleNthRequest(int order, HttpHandler special) {
        String normal = completion("stop", "{\"title\":\"" + RESPONSE_SECRET + "\",\"items\":[]}");
        server.removeContext("/");
        server.createContext("/", exchange -> {
            record(exchange);
            if (requests.size() == order) {
                special.handle(exchange);
            } else {
                send(exchange, 200, normal, Map.of());
            }
        });
    }

    private static void send(HttpExchange exchange, int status, String body, Map<String, String> headers)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        headers.forEach(exchange.getResponseHeaders()::add);
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private void awaitRelease() {
        try {
            release.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** 두 방식의 설정을 모두 넣고 {@code setting}의 주소와 제한 시간만 {@code url}, {@code timeout}으로 둔다. */
    private void withClient(Setting setting, String url, String timeout, Consumer<AiClient> test) {
        boolean openAi = setting == Setting.OPENAI;
        new ApplicationContextRunner()
                .withUserConfiguration(OpenAiClientConfig.class, OllamaClientConfig.class)
                .withPropertyValues(
                        "cashnest.ai.provider=" + setting.provider,
                        "cashnest.ai.openai.api-key=" + KEY,
                        "cashnest.ai.openai.base-url=" + (openAi ? url : UNUSED_URL),
                        "cashnest.ai.openai.text-model=" + Setting.OPENAI.textModel,
                        "cashnest.ai.openai.vision-model=" + Setting.OPENAI.visionModel,
                        "cashnest.ai.openai.temperature=0.2",
                        "cashnest.ai.openai.timeout=" + (openAi ? timeout : "5s"),
                        "cashnest.ai.ollama.base-url=" + (openAi ? UNUSED_URL : url),
                        "cashnest.ai.ollama.text-model=" + Setting.OLLAMA.textModel,
                        "cashnest.ai.ollama.vision-model=" + Setting.OLLAMA.visionModel,
                        "cashnest.ai.ollama.temperature=0.2",
                        "cashnest.ai.ollama.timeout=" + (openAi ? "5s" : timeout))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    test.accept(context.getBean(AiClient.class));
                });
    }

    private static AiRequest<ScanResult> request(AiImage... images) {
        return new AiRequest<>(AiFeature.UPLOAD_SCAN, SYSTEM_PROMPT, USER_TEXT, List.of(images), ScanResult.class);
    }

    private static Reply ok(String body) {
        return new Reply(200, body, Delay.NONE);
    }

    private static Reply error(int status, String code) {
        return error(status, code, PROVIDER_SECRET);
    }

    private static Reply error(int status, String code, String message) {
        String codeJson = code == null ? "null" : "\"" + code + "\"";
        return new Reply(status, "{\"error\":{\"message\":\"" + message
                + "\",\"type\":\"invalid_request_error\",\"param\":null,\"code\":" + codeJson + "}}", Delay.NONE);
    }

    private static String jsonString(String value) {
        return value == null ? "null" : JSON.writeValueAsString(value);
    }

    private static String envelope(String choices) {
        return "{\"id\":\"chatcmpl-test\",\"object\":\"chat.completion\",\"created\":1,"
                + "\"model\":\"test-text-model\",\"choices\":[" + choices + "]}";
    }

    private static String choice(String finishReason, String messageFields) {
        return "{\"index\":0,\"finish_reason\":\"" + finishReason + "\",\"logprobs\":null,"
                + "\"message\":{\"role\":\"assistant\"," + messageFields + "}}";
    }

    private static String completion(String finishReason, String content) {
        return envelope(choice(finishReason, "\"content\":" + jsonString(content) + ",\"refusal\":null"));
    }

    private static String refusal(String content) {
        return envelope(choice("stop", "\"content\":" + jsonString(content) + ",\"refusal\":\"" + RESPONSE_SECRET
                + "\""));
    }

    private static Arguments failure(String name, Reply reply, AiFailureType expected) {
        return Arguments.of(Named.of(name, reply), expected);
    }

    private static Stream<Arguments> failureCases() {
        String valid = "{\"title\":\"" + RESPONSE_SECRET + "\",\"items\":[]}";
        return Stream.of(
                failure("400", error(400, "invalid_value"), AiFailureType.PROVIDER_ERROR),
                failure("401", error(401, "invalid_api_key"), AiFailureType.PROVIDER_ERROR),
                failure("429", error(429, "rate_limit_exceeded"), AiFailureType.PROVIDER_ERROR),
                failure("500", error(500, null), AiFailureType.PROVIDER_ERROR),
                failure("503", error(503, null), AiFailureType.PROVIDER_ERROR),
                failure("context length", error(400, "context_length_exceeded"), AiFailureType.CONTEXT_EXCEEDED),
                failure("finish_reason length", ok(completion("length", valid)), AiFailureType.TRUNCATED),
                failure("content_filter", ok(completion("content_filter", valid)), AiFailureType.FILTERED),
                failure("refusal with empty content", ok(refusal("")), AiFailureType.FILTERED),
                failure("refusal with null content", ok(refusal(null)), AiFailureType.FILTERED),
                failure("tool_calls", ok(envelope(choice("tool_calls", "\"content\":null,\"refusal\":null,"
                        + "\"tool_calls\":[{\"id\":\"call_1\",\"type\":\"function\","
                        + "\"function\":{\"name\":\"f\",\"arguments\":\"{}\"}}]"))), AiFailureType.INVALID_FORMAT),
                failure("empty choices", ok(envelope("")), AiFailureType.EMPTY),
                failure("blank content", ok(completion("stop", "  \n ")), AiFailureType.EMPTY),
                failure("content null literal", ok(completion("stop", "null")), AiFailureType.EMPTY),
                failure("content is not JSON", ok(completion("stop", RESPONSE_SECRET + " plain text")),
                        AiFailureType.INVALID_FORMAT),
                failure("content has wrong field type",
                        ok(completion("stop", "{\"title\":\"t\",\"items\":\"" + RESPONSE_SECRET + "\"}")),
                        AiFailureType.INVALID_FORMAT),
                failure("200 body is not JSON", ok("<html>" + RESPONSE_SECRET + "</html>"),
                        AiFailureType.INVALID_FORMAT));
    }

    /** 방식마다 {@code cases}를 되풀이하고 방식을 첫 인자로 붙인다. */
    private static Stream<Arguments> forEachSetting(Supplier<Stream<Arguments>> cases) {
        return Arrays.stream(Setting.values()).flatMap(setting -> cases.get().map(arguments ->
                Arguments.of(Stream.concat(Stream.of(setting), Arrays.stream(arguments.get())).toArray())));
    }

    static Stream<Arguments> failures() {
        return forEachSetting(OpenAiCompatibleClientTest::failureCases);
    }

    private static void assertCallFails(AiClient client, AiFailureType expected) {
        assertThatThrownBy(() -> client.call(request()))
                .isInstanceOfSatisfying(AiCallException.class, e -> {
                    assertThat(e.failureType()).isEqualTo(expected);
                    assertThat(e.getCause()).isNull();
                    assertThat(e.getSuppressed()).isEmpty();
                    assertThat(String.valueOf(e.getMessage())).doesNotContain(KEY, SYSTEM_PROMPT, USER_TEXT,
                            RESPONSE_SECRET, PROVIDER_SECRET);
                });
    }

    private static void assertNoSecrets(CapturedOutput output) {
        assertThat(output.getAll()).doesNotContain(KEY, SYSTEM_PROMPT, USER_TEXT, RESPONSE_SECRET, PROVIDER_SECRET,
                IMAGE_BASE64);
    }

    @ParameterizedTest
    @EnumSource(Setting.class)
    void sendsTheExpectedTextRequest(Setting setting) {
        withClient(setting, baseUrl, "5s", client -> client.call(request()));

        assertThat(requests).hasSize(1);
        RecordedRequest sent = requests.get(0);
        assertThat(sent.method()).isEqualTo("POST");
        assertThat(sent.path()).isEqualTo("/v1/chat/completions");
        assertThat(sent.authorization()).isEqualTo(setting.authorization);
        JsonNode body = JSON.readTree(sent.body());
        assertThat(body.path("model").asString()).isEqualTo(setting.textModel);
        assertThat(body.path("temperature").asDouble()).isEqualTo(0.2);
        assertThat(body.path("messages").size()).isEqualTo(2);
        assertThat(body.path("messages").path(0).path("role").asString()).isEqualTo("system");
        assertThat(body.path("messages").path(0).path("content").asString()).isEqualTo(SYSTEM_PROMPT);
        assertThat(body.path("messages").path(1).path("role").asString()).isEqualTo("user");
        assertThat(body.path("messages").path(1).path("content").asString()).isEqualTo(USER_TEXT);
        JsonNode format = body.path("response_format");
        assertThat(format.path("type").asString()).isEqualTo("json_schema");
        assertThat(format.path("json_schema").path("schema").path("properties").propertyNames())
                .containsExactlyInAnyOrder("title", "items");
    }

    @ParameterizedTest
    @EnumSource(Setting.class)
    void sendsImagesWithMimeTypeAndBase64ToTheVisionModel(Setting setting) {
        withClient(setting, baseUrl, "5s",
                client -> client.call(request(new AiImage(IMAGE_BYTES, "image/png"))));

        assertThat(requests).hasSize(1);
        JsonNode body = JSON.readTree(requests.get(0).body());
        assertThat(body.path("model").asString()).isEqualTo(setting.visionModel);
        JsonNode parts = body.path("messages").path(1).path("content");
        assertThat(parts.size()).isEqualTo(2);
        assertThat(parts.path(0).path("type").asString()).isEqualTo("text");
        assertThat(parts.path(0).path("text").asString()).isEqualTo(USER_TEXT);
        assertThat(parts.path(1).path("type").asString()).isEqualTo("image_url");
        assertThat(parts.path(1).path("image_url").path("url").asString())
                .isEqualTo("data:image/png;base64," + IMAGE_BASE64);
    }

    @ParameterizedTest
    @EnumSource(Setting.class)
    void convertsTheResponseToTheResultRecordWithoutLogging(Setting setting, CapturedOutput output) {
        reply = ok(completion("stop",
                "{\"title\":\"" + RESPONSE_SECRET + "\",\"items\":[\"a\",\"b\"]}"));

        withClient(setting, baseUrl, "5s",
                client -> assertThat(client.call(request(new AiImage(IMAGE_BYTES, "image/png"))))
                        .isEqualTo(new ScanResult(RESPONSE_SECRET, List.of("a", "b"))));

        assertNoSecrets(output);
    }

    @ParameterizedTest
    @EnumSource(Setting.class)
    void emptyListInTheResultIsNotAFailure(Setting setting) {
        reply = ok(completion("stop", "{\"title\":\"t\",\"items\":[]}"));

        withClient(setting, baseUrl, "5s", client -> assertThat(client.call(request()))
                .isEqualTo(new ScanResult("t", List.of())));
    }

    @ParameterizedTest
    @MethodSource("failures")
    void failureIsReportedByTypeWithoutRetryOrLeak(Setting setting, Reply failing, AiFailureType expected,
                                                   CapturedOutput output) {
        reply = failing;

        withClient(setting, baseUrl, "5s", client -> assertCallFails(client, expected));

        assertThat(requests).hasSize(1);
        assertNoSecrets(output);
    }

    @ParameterizedTest
    @EnumSource(Setting.class)
    void conversionFailureDoesNotLogTheResponseText(Setting setting, CapturedOutput output) {
        reply = ok(completion("stop", "{\"title\": " + RESPONSE_SECRET));

        withClient(setting, baseUrl, "5s", client -> assertCallFails(client, AiFailureType.INVALID_FORMAT));

        assertNoSecrets(output);
    }

    @ParameterizedTest
    @EnumSource(Setting.class)
    void delayedResponseIsTimeout(Setting setting, CapturedOutput output) {
        reply = new Reply(200, completion("stop", "{\"title\":\"t\",\"items\":[]}"), Delay.BEFORE_HEADERS);

        withClient(setting, baseUrl, "1s", client -> assertCallFails(client, AiFailureType.TIMEOUT));

        assertThat(requests).hasSize(1);
        assertNoSecrets(output);
    }

    @ParameterizedTest
    @EnumSource(Setting.class)
    void delayedBodyAfterHeadersIsTimeout(Setting setting, CapturedOutput output) {
        reply = new Reply(200, completion("stop", "{\"title\":\"t\",\"items\":[]}"), Delay.AFTER_HEADERS);

        withClient(setting, baseUrl, "1s", client -> assertCallFails(client, AiFailureType.TIMEOUT));

        assertThat(requests).hasSize(1);
        assertNoSecrets(output);
    }

    @ParameterizedTest
    @EnumSource(Setting.class)
    void refusedConnectionIsProviderError(Setting setting, CapturedOutput output) {
        server.stop(0);

        withClient(setting, baseUrl, "5s", client -> assertCallFails(client, AiFailureType.PROVIDER_ERROR));

        assertNoSecrets(output);
    }

    private static Stream<Arguments> resendInvitingCases() {
        return Stream.of(
                Arguments.of(Named.of("408", 408), Map.of()),
                Arguments.of(Named.of("503 Retry-After 0", 503), Map.of("Retry-After", "0")),
                Arguments.of(Named.of("307", 307), Map.of("Location", REDIRECT_PATH)),
                Arguments.of(Named.of("308", 308), Map.of("Location", REDIRECT_PATH)));
    }

    static Stream<Arguments> resendInvitingResponses() {
        return forEachSetting(OpenAiCompatibleClientTest::resendInvitingCases);
    }

    @ParameterizedTest
    @MethodSource("resendInvitingResponses")
    void requestIsNotResentByTheHttpLayer(Setting setting, int status, Map<String, String> headers,
                                          CapturedOutput output) {
        handleNthRequest(1, exchange -> send(exchange, status, error(status, null).body(), headers));

        withClient(setting, baseUrl, "5s", client -> {
            Throwable thrown = catchThrowable(() -> client.call(request()));

            assertSoftly(softly -> {
                // 다른 경로로 프롬프트가 다시 가지 않았는지도 함께 확인한다
                softly.assertThat(requests).extracting(RecordedRequest::path)
                        .containsExactly("/v1/chat/completions");
                assertProviderError(softly, thrown);
            });
        });

        assertNoSecrets(output);
    }

    static Stream<Arguments> redirectsToAnotherHost() {
        return forEachSetting(() -> Stream.of(Arguments.of(307), Arguments.of(308)));
    }

    @ParameterizedTest
    @MethodSource("redirectsToAnotherHost")
    void redirectToAnotherHostIsNotFollowed(Setting setting, int status, CapturedOutput output) throws IOException {
        List<String> otherHostRequests = new CopyOnWriteArrayList<>();
        HttpServer other = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        other.createContext("/", exchange -> {
            otherHostRequests.add(exchange.getRequestURI().getPath());
            send(exchange, 200, completion("stop", "{\"title\":\"t\",\"items\":[]}"), Map.of());
        });
        other.start();
        try {
            String location = "http://localhost:" + other.getAddress().getPort() + REDIRECT_PATH;
            handleNthRequest(1, exchange -> send(exchange, status, error(status, null).body(),
                    Map.of("Location", location)));

            withClient(setting, baseUrl, "5s", client -> {
                Throwable thrown = catchThrowable(() -> client.call(request()));

                assertSoftly(softly -> {
                    softly.assertThat(otherHostRequests).isEmpty();
                    softly.assertThat(requests).hasSize(1);
                    assertProviderError(softly, thrown);
                });
            });
        } finally {
            other.stop(0);
        }

        assertNoSecrets(output);
    }

    @ParameterizedTest
    @EnumSource(Setting.class)
    void requestOnReusedConnectionThatDropsIsNotResent(Setting setting, CapturedOutput output) {
        // 두 번째 요청은 본문을 다 읽은 뒤 응답 없이 연결을 닫는다
        handleNthRequest(2, HttpExchange::close);

        withClient(setting, baseUrl, "5s", client -> {
            client.call(request());
            Throwable thrown = catchThrowable(() -> client.call(request()));

            // 연결이 재사용되지 않으면 이 테스트는 의미가 없다
            assertThat(clientPorts).hasSizeGreaterThanOrEqualTo(2);
            assertThat(clientPorts.get(1)).isEqualTo(clientPorts.get(0));
            assertSoftly(softly -> {
                softly.assertThat(requests).hasSize(2);
                assertProviderError(softly, thrown);
            });
        });

        assertNoSecrets(output);
    }

    @Test
    void ollamaTurnsReasoningOffForTextAndImageRequests() {
        withClient(Setting.OLLAMA, baseUrl, "5s", client -> {
            client.call(request());
            client.call(request(new AiImage(IMAGE_BYTES, "image/png")));
        });

        assertThat(requests).hasSize(2).allSatisfy(sent ->
                assertThat(JSON.readTree(sent.body()).path("reasoning_effort").asString("")).isEqualTo("none"));
    }

    @Test
    void openAiRequestHasNoReasoningEffortField() {
        withClient(Setting.OPENAI, baseUrl, "5s", client -> {
            client.call(request());
            client.call(request(new AiImage(IMAGE_BYTES, "image/png")));
        });

        assertThat(requests).hasSize(2).allSatisfy(sent ->
                assertThat(JSON.readTree(sent.body()).has("reasoning_effort")).isFalse());
    }

    @Test
    void ollamaRequestNeverCarriesTheOpenAiKey() {
        withClient(Setting.OLLAMA, baseUrl, "5s", client -> {
            client.call(request());
            client.call(request(new AiImage(IMAGE_BYTES, "image/png")));
        });

        assertThat(requests).hasSize(2).allSatisfy(sent -> {
            assertThat(sent.authorizations()).containsExactly("Bearer ollama");
            assertThat(sent.headers()).doesNotContain(KEY);
            assertThat(sent.body()).doesNotContain(KEY);
        });
    }

    static Stream<Arguments> ollamaErrors() {
        return Stream.of(
                Arguments.of(Named.of("404 model not found",
                        error(404, null, "model 'test-ollama-text-model' not found"))),
                // 메시지의 문구로 실패 종류를 추측하지 않는다
                Arguments.of(Named.of("400 context exceeded message",
                        error(400, null, "the input length exceeds the context length"))));
    }

    @ParameterizedTest
    @MethodSource("ollamaErrors")
    void ollamaErrorWithoutCodeIsProviderError(Reply failing, CapturedOutput output) {
        reply = failing;

        withClient(Setting.OLLAMA, baseUrl, "5s",
                client -> assertCallFails(client, AiFailureType.PROVIDER_ERROR));

        assertThat(requests).hasSize(1);
        assertNoSecrets(output);
    }

    @Test
    void ollamaRequestIgnoresTheJvmProxy() throws IOException {
        List<String> proxied = callWithJvmProxy(Setting.OLLAMA);

        assertThat(proxied).as("가짜 프록시가 받은 요청").isEmpty();
        assertThat(requests).hasSize(1);
    }

    // 기존 동작 유지. 위 테스트의 프록시 환경이 실제로 만들어진다는 대조군이기도 하다
    @Test
    void openAiRequestFollowsTheJvmProxy() throws IOException {
        List<String> proxied = callWithJvmProxy(Setting.OPENAI);

        assertThat(proxied).as("가짜 프록시가 받은 요청").containsExactly(baseUrl + "/chat/completions");
        assertThat(requests).isEmpty();
    }

    /**
     * JVM 프록시 설정이 가짜 프록시를 가리키는 동안 클라이언트를 만들어 한 번 호출하고, 가짜 프록시가 받은 요청의
     * URI를 돌려준다. 가짜 프록시는 요청을 넘기지 않고 가짜 서버와 같은 정상 응답을 직접 돌려준다.
     */
    private List<String> callWithJvmProxy(Setting setting) throws IOException {
        List<String> proxied = new CopyOnWriteArrayList<>();
        HttpServer proxy = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        proxy.createContext("/", exchange -> {
            proxied.add(exchange.getRequestURI().toString());
            exchange.getRequestBody().readAllBytes();
            send(exchange, 200, reply.body(), Map.of());
        });
        proxy.start();
        try {
            // 빈 nonProxyHosts는 127.0.0.1도 프록시로 보내게 한다
            Map<String, String> properties = Map.of(
                    "http.proxyHost", "127.0.0.1",
                    "http.proxyPort", String.valueOf(proxy.getAddress().getPort()),
                    "http.nonProxyHosts", "");
            withSystemProperties(properties, () -> withClient(setting, baseUrl, "5s",
                    client -> assertThat(client.call(request())).isEqualTo(new ScanResult("t", List.of()))));
        } finally {
            proxy.stop(0);
        }
        return proxied;
    }

    /** {@code action}을 실행하는 동안만 시스템 프로퍼티를 바꾸고, 실패해도 원래 상태로 되돌린다. */
    private static void withSystemProperties(Map<String, String> properties, Runnable action) {
        Map<String, String> previous = new HashMap<>();
        properties.keySet().forEach(name -> previous.put(name, System.getProperty(name)));
        try {
            properties.forEach(System::setProperty);
            action.run();
        } finally {
            previous.forEach((name, value) -> {
                if (value == null) {
                    System.clearProperty(name);
                } else {
                    System.setProperty(name, value);
                }
            });
        }
    }

    private static void assertProviderError(SoftAssertions softly, Throwable thrown) {
        softly.assertThat(thrown).isInstanceOfSatisfying(AiCallException.class, e -> {
            assertThat(e.failureType()).isEqualTo(AiFailureType.PROVIDER_ERROR);
            assertThat(e.getCause()).isNull();
        });
    }
}
