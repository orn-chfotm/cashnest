package com.cashnest.upload.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import com.cashnest.ai.client.AiRequest;
import com.cashnest.ai.client.openaicompat.OpenAiCompatibleClient;
import com.cashnest.ai.client.openaicompat.OpenAiCompatibleSettings;
import com.cashnest.ai.domain.AiFeature;
import com.cashnest.upload.duplicate.DuplicateAnswer;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 업로드 추출이 AI에 실제로 보내는 JSON Schema와 응답 읽기를 로컬 가짜 HTTP 서버로 확인한다. */
class AnswerSchemaTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private HttpServer server;
    private volatile String content = "{}";
    private volatile String requestBody;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] body = ("{\"id\":\"chatcmpl-test\",\"object\":\"chat.completion\",\"created\":1,"
                    + "\"model\":\"test-model\",\"choices\":[{\"index\":0,\"finish_reason\":\"stop\","
                    + "\"logprobs\":null,\"message\":{\"role\":\"assistant\",\"content\":"
                    + JSON.writeValueAsString(content) + ",\"refusal\":null}}]}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void textSchemaKeepsDeclarationOrderAndAllowsNull() {
        JsonNode schema = sentSchema(TextAnswer.class);

        assertThat(types(schema)).containsExactly(entry("lines", "array"));
        assertThat(types(schema.path("properties").path("lines").path("items"))).containsExactly(
                entry("line", "integer"),
                entry("transaction", "boolean"),
                entry("date", "string|null"),
                entry("amount", "integer|null"),
                entry("type", "string|null"),
                entry("category", "string|null"),
                entry("memo", "string|null"),
                entry("paymentMethod", "string|null"));
    }

    @Test
    void receiptSchemaKeepsDeclarationOrderAndAllowsNull() {
        JsonNode schema = sentSchema(ReceiptAnswer.class);

        assertThat(types(schema)).containsExactly(
                entry("date", "string|null"),
                entry("amount", "integer|null"),
                entry("type", "string|null"),
                entry("category", "string|null"),
                entry("memo", "string|null"),
                entry("paymentMethod", "string|null"));
    }

    @Test
    void columnsSchemaKeepsDeclarationOrderAndAllowsNull() {
        JsonNode schema = sentSchema(ColumnsAnswer.class);

        assertThat(types(schema)).containsExactly(
                entry("headerRow", "integer"),
                entry("dateColumn", "string|null"),
                entry("amountColumn", "string|null"),
                entry("typeColumn", "string|null"),
                entry("memoColumn", "string|null"),
                entry("paymentMethodColumn", "string|null"),
                entry("typeRule", "string"),
                entry("incomeValues", "array|null"),
                entry("expenseValues", "array|null"),
                entry("withdrawalColumn", "string|null"),
                entry("depositColumn", "string|null"),
                entry("negativeType", "string|null"));
    }

    @Test
    void categorySchemaKeepsDeclarationOrderAndAllowsNull() {
        JsonNode schema = sentSchema(CategoryAnswer.class);

        assertThat(types(schema)).containsExactly(entry("choices", "array"));
        assertThat(types(schema.path("properties").path("choices").path("items"))).containsExactly(
                entry("number", "integer"),
                entry("category", "string|null"));
    }

    @Test
    void duplicateSchemaKeepsDeclarationOrderAndAllowsNullReason() {
        JsonNode schema = sentSchema(DuplicateAnswer.class);

        assertThat(types(schema)).containsExactly(entry("answers", "array"));
        assertThat(types(schema.path("properties").path("answers").path("items"))).containsExactly(
                entry("pair", "integer"),
                entry("suspected", "boolean"),
                entry("reason", "string|null"));
    }

    @Test
    void readsNumberStringAndNullAmount() {
        content = "{\"lines\":[{\"line\":1,\"transaction\":true,\"amount\":2500},"
                + "{\"line\":2,\"transaction\":true,\"amount\":null},"
                + "{\"line\":3,\"transaction\":true,\"amount\":\"2500\"}]}";
        assertThat(call(TextAnswer.class).lines()).extracting(TextAnswer.Line::amount)
                .containsExactly("2500", null, "2500");

        content = "{\"amount\":2500}";
        assertThat(call(ReceiptAnswer.class).amount()).isEqualTo("2500");

        content = "{\"amount\":null}";
        assertThat(call(ReceiptAnswer.class).amount()).isNull();
    }

    private JsonNode sentSchema(Class<?> resultType) {
        call(resultType);
        return JSON.readTree(requestBody).path("response_format").path("json_schema").path("schema");
    }

    private <T> T call(Class<T> resultType) {
        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
        OpenAiCompatibleClient client = new OpenAiCompatibleClient(new OpenAiCompatibleSettings(baseUrl,
                "test-key", "test-model", "test-model", 0.2, Duration.ofSeconds(5), null, Proxy.NO_PROXY));
        return client.call(new AiRequest<>(AiFeature.UPLOAD_SCAN, "system", "user", List.of(), resultType));
    }

    /** 객체 스키마의 속성 순서대로 타입을 모은다. 모든 속성이 required이고 다른 속성은 막는지도 확인한다. */
    private static Map<String, String> types(JsonNode object) {
        Map<String, String> types = new LinkedHashMap<>();
        for (String name : object.path("properties").propertyNames()) {
            JsonNode type = object.path("properties").path(name).path("type");
            types.put(name, type.isArray()
                    ? type.valueStream().map(JsonNode::asString).collect(Collectors.joining("|"))
                    : type.asString());
        }
        assertThat(object.path("required").valueStream().map(JsonNode::asString))
                .containsExactlyInAnyOrderElementsOf(types.keySet());
        assertThat(object.path("additionalProperties").isBoolean()).isTrue();
        assertThat(object.path("additionalProperties").asBoolean()).isFalse();
        return types;
    }
}
