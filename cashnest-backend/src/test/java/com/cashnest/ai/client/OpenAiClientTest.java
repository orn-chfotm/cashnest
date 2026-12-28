package com.cashnest.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import com.cashnest.ai.config.AiClientConfig;
import com.cashnest.ai.domain.AiFeature;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** OpenAI 구현을 로컬 가짜 HTTP 서버로 확인한다. Bean은 AiClientConfig로 만든다. */
@ExtendWith(OutputCaptureExtension.class)
class OpenAiClientTest {

    private static final String KEY = "sk-test-FAKE-KEY-9d1c";
    private static final String SYSTEM_PROMPT = "SYSTEM-PROMPT-SECRET-2b7e";
    private static final String USER_TEXT = "USER-TEXT-SECRET-5c1a";
    private static final String RESPONSE_SECRET = "RESPONSE-SECRET-77be";
    private static final String PROVIDER_SECRET = "PROVIDER-SECRET-e3f0";
    private static final byte[] IMAGE_BYTES = {1, 2, 3, 4};
    private static final String IMAGE_BASE64 = "AQIDBA==";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    record ScanResult(String title, List<String> items) {
    }

    /** 가짜 서버의 응답 방식. */
    private enum Delay {
        NONE,
        BEFORE_HEADERS,
        AFTER_HEADERS
    }

    private record Reply(int status, String body, Delay delay) {
    }

    private record RecordedRequest(String method, String path, String authorization, String body) {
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
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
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

    private void withClient(String url, String timeout, Consumer<AiClient> test) {
        new ApplicationContextRunner()
                .withUserConfiguration(AiClientConfig.class)
                .withPropertyValues(
                        "cashnest.ai.provider=openai",
                        "cashnest.ai.openai.api-key=" + KEY,
                        "cashnest.ai.openai.base-url=" + url,
                        "cashnest.ai.openai.text-model=test-text-model",
                        "cashnest.ai.openai.vision-model=test-vision-model",
                        "cashnest.ai.openai.temperature=0.2",
                        "cashnest.ai.openai.timeout=" + timeout)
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
        String codeJson = code == null ? "null" : "\"" + code + "\"";
        return new Reply(status, "{\"error\":{\"message\":\"" + PROVIDER_SECRET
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

    static Stream<Arguments> failures() {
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

    @Test
    void sendsTheExpectedTextRequest() {
        withClient(baseUrl, "5s", client -> client.call(request()));

        assertThat(requests).hasSize(1);
        RecordedRequest sent = requests.get(0);
        assertThat(sent.method()).isEqualTo("POST");
        assertThat(sent.path()).isEqualTo("/v1/chat/completions");
        assertThat(sent.authorization()).isEqualTo("Bearer " + KEY);
        JsonNode body = JSON.readTree(sent.body());
        assertThat(body.path("model").asString()).isEqualTo("test-text-model");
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

    @Test
    void sendsImagesWithMimeTypeAndBase64ToTheVisionModel() {
        withClient(baseUrl, "5s", client -> client.call(request(new AiImage(IMAGE_BYTES, "image/png"))));

        assertThat(requests).hasSize(1);
        JsonNode body = JSON.readTree(requests.get(0).body());
        assertThat(body.path("model").asString()).isEqualTo("test-vision-model");
        JsonNode parts = body.path("messages").path(1).path("content");
        assertThat(parts.size()).isEqualTo(2);
        assertThat(parts.path(0).path("type").asString()).isEqualTo("text");
        assertThat(parts.path(0).path("text").asString()).isEqualTo(USER_TEXT);
        assertThat(parts.path(1).path("type").asString()).isEqualTo("image_url");
        assertThat(parts.path(1).path("image_url").path("url").asString())
                .isEqualTo("data:image/png;base64," + IMAGE_BASE64);
    }

    @Test
    void convertsTheResponseToTheResultRecordWithoutLogging(CapturedOutput output) {
        reply = ok(completion("stop",
                "{\"title\":\"" + RESPONSE_SECRET + "\",\"items\":[\"a\",\"b\"]}"));

        withClient(baseUrl, "5s", client -> assertThat(client.call(request(new AiImage(IMAGE_BYTES, "image/png"))))
                .isEqualTo(new ScanResult(RESPONSE_SECRET, List.of("a", "b"))));

        assertNoSecrets(output);
    }

    @Test
    void emptyListInTheResultIsNotAFailure() {
        reply = ok(completion("stop", "{\"title\":\"t\",\"items\":[]}"));

        withClient(baseUrl, "5s", client -> assertThat(client.call(request()))
                .isEqualTo(new ScanResult("t", List.of())));
    }

    @ParameterizedTest
    @MethodSource("failures")
    void failureIsReportedByTypeWithoutRetryOrLeak(Reply failing, AiFailureType expected, CapturedOutput output) {
        reply = failing;

        withClient(baseUrl, "5s", client -> assertCallFails(client, expected));

        assertThat(requests).hasSize(1);
        assertNoSecrets(output);
    }

    @Test
    void conversionFailureDoesNotLogTheResponseText(CapturedOutput output) {
        reply = ok(completion("stop", "{\"title\": " + RESPONSE_SECRET));

        withClient(baseUrl, "5s", client -> assertCallFails(client, AiFailureType.INVALID_FORMAT));

        assertNoSecrets(output);
    }

    @Test
    void delayedResponseIsTimeout(CapturedOutput output) {
        reply = new Reply(200, completion("stop", "{\"title\":\"t\",\"items\":[]}"), Delay.BEFORE_HEADERS);

        withClient(baseUrl, "1s", client -> assertCallFails(client, AiFailureType.TIMEOUT));

        assertThat(requests).hasSize(1);
        assertNoSecrets(output);
    }

    @Test
    void delayedBodyAfterHeadersIsTimeout(CapturedOutput output) {
        reply = new Reply(200, completion("stop", "{\"title\":\"t\",\"items\":[]}"), Delay.AFTER_HEADERS);

        withClient(baseUrl, "1s", client -> assertCallFails(client, AiFailureType.TIMEOUT));

        assertThat(requests).hasSize(1);
        assertNoSecrets(output);
    }

    @Test
    void refusedConnectionIsProviderError(CapturedOutput output) {
        server.stop(0);

        withClient(baseUrl, "5s", client -> assertCallFails(client, AiFailureType.PROVIDER_ERROR));

        assertNoSecrets(output);
    }

    static Stream<Arguments> resendInvitingResponses() {
        return Stream.of(
                Arguments.of(Named.of("408", 408), Map.of()),
                Arguments.of(Named.of("503 Retry-After 0", 503), Map.of("Retry-After", "0")),
                Arguments.of(Named.of("307", 307), Map.of("Location", REDIRECT_PATH)),
                Arguments.of(Named.of("308", 308), Map.of("Location", REDIRECT_PATH)));
    }

    @ParameterizedTest
    @MethodSource("resendInvitingResponses")
    void requestIsNotResentByTheHttpLayer(int status, Map<String, String> headers, CapturedOutput output) {
        handleNthRequest(1, exchange -> send(exchange, status, error(status, null).body(), headers));

        withClient(baseUrl, "5s", client -> {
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

    @Test
    void requestOnReusedConnectionThatDropsIsNotResent(CapturedOutput output) {
        // 두 번째 요청은 본문을 다 읽은 뒤 응답 없이 연결을 닫는다
        handleNthRequest(2, HttpExchange::close);

        withClient(baseUrl, "5s", client -> {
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

    private static void assertProviderError(SoftAssertions softly, Throwable thrown) {
        softly.assertThat(thrown).isInstanceOfSatisfying(AiCallException.class, e -> {
            assertThat(e.failureType()).isEqualTo(AiFailureType.PROVIDER_ERROR);
            assertThat(e.getCause()).isNull();
        });
    }
}
