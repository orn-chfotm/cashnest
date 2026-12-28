package com.cashnest.global.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.support.ApiTestSupport;
import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.Option;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** GET /v3/api-docs로 생성된 문서가 swagger 문서화 규칙 8의 확인 표와 같은지 본다. */
class OpenApiDocsTest extends ApiTestSupport {

    private static final String SCHEMA_PREFIX = "#/components/schemas/";

    private DocumentContext docs;

    @BeforeEach
    void loadDocs() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        docs = JsonPath.using(Configuration.builder().options(Option.SUPPRESS_EXCEPTIONS).build()).parse(body);
    }

    @Test
    void failResponseIsTheSchemaOfDeclaredErrors() {
        assertThat(contentSchemaRefs("/api/ledgers/{id}", "get", "404"))
                .containsExactly(SCHEMA_PREFIX + "FailResponse");
    }

    @Test
    void successDataTypeComesFromTheReturnType() {
        Map<String, Object> single = resolve(contentSchema("/api/ledgers/{id}", "get", "200"));
        assertThat(ref(property(single, "data"))).isEqualTo(SCHEMA_PREFIX + "LedgerResponse");

        Map<String, Object> page = resolve(property(resolve(contentSchema("/api/ledgers", "get", "200")), "data"));
        assertThat(properties(page)).containsKeys("items", "page", "size", "totalElements", "totalPages");
        assertThat(ref(itemsOf(property(page, "items")))).isEqualTo(SCHEMA_PREFIX + "LedgerResponse");
    }

    @Test
    void commonErrorsAreAddedByTheCustomizer() {
        assertThat(responseCodes("/api/ledgers", "post")).contains("401", "403", "500");
        assertThat(responseCodes("/api/ledgers", "get")).contains("401", "500").doesNotContain("403");
        assertThat(responseCodes("/api/auth/login", "post")).contains("403", "500");
        assertThat(description("/api/auth/login", "post", "401"))
                .contains("AUTH_INVALID_CREDENTIALS")
                .doesNotContain("`UNAUTHORIZED`");
    }

    @Test
    void declaredResponseIsKeptOverTheCommonOne() {
        assertThat(description("/api/auth/refresh", "post", "401")).contains("AUTH_REFRESH_INVALID");
    }

    @Test
    void noContentResponsesHaveNoBody() {
        assertThat(responseCodes("/api/ledgers/{id}", "delete")).contains("204");
        assertThat(operation("/api/ledgers/{id}", "delete", "responses", "204", "content")).isNull();
        assertThat(responseCodes("/api/auth/refresh", "post")).contains("204", "401").doesNotContain("200");
    }

    @Test
    void securityParametersAreHidden() {
        assertThat(parameterNames("/api/ledgers/{id}", "get")).contains("id").doesNotContain("userId");
        assertThat(responseCodes("/api/auth/csrf", "get")).contains("204");
        assertThat(parameterNames("/api/auth/csrf", "get")).doesNotContain("csrfToken");
    }

    @Test
    void searchConditionIsExpandedIntoQueryParameters() {
        assertThat(parameterNames("/api/ledgers", "get")).contains("type", "page", "size", "from", "to", "keyword");
    }

    @Test
    void validationOnlyMethodsAreNotQueryParameters() {
        assertThat(parameterNames("/api/ledgers", "get"))
                .contains("from", "to", "type", "categoryId", "tagId", "keyword", "page", "size", "sort")
                .doesNotContain("dateRangeValid", "sortValid");
    }

    @Test
    void validationConstraintsAreReflectedInTheSchema() {
        Map<String, Object> request = schema("LedgerRequest");
        Map<String, Object> amount = property(request, "amount");
        assertThat(((Number) amount.get("minimum")).longValue()).isEqualTo(1L);
        assertThat(((Number) amount.get("maximum")).longValue()).isEqualTo(10_000_000_000L);
        assertThat(requiredOf(request)).contains("type");
    }

    @Test
    void validationOnlyMethodsAreNotRequestFields() {
        assertThat(properties(schema("LedgerRequest"))).doesNotContainKey("ledgerDateInRange");
    }

    @Test
    void securityRequirementIsOnLoginRequiredApisOnly() {
        List<Map<String, Object>> ledgers = docs.read("$.paths['/api/ledgers'].get.security[*]");
        assertThat(ledgers).anyMatch(requirement -> requirement.containsKey("cookieAuth"));
        assertThat(operation("/api/auth/login", "post", "security")).isNull();
    }

    @Test
    void userApiTagIsNamedUser() {
        List<String> tagNames = docs.read("$.tags[*].name");
        assertThat(tagNames).contains("사용자").doesNotContain("회원");
    }

    @Test
    void aiUsageApiFollowsTheSameRules() {
        Map<String, Object> data = resolve(property(resolve(contentSchema("/api/ai/usages", "get", "200")), "data"));
        assertThat(ref(itemsOf(property(data, "items")))).isEqualTo(SCHEMA_PREFIX + "AiUsageResponse");
        assertThat(responseCodes("/api/ai/usages", "get")).contains("200", "401", "500").doesNotContain("403");
        assertThat(operation("/api/ai/usages", "get", "parameters")).isNull();
        List<Map<String, Object>> security = docs.read("$.paths['/api/ai/usages'].get.security[*]");
        assertThat(security).anyMatch(requirement -> requirement.containsKey("cookieAuth"));
    }

    private Object operation(String path, String method, String... keys) {
        StringBuilder jsonPath = new StringBuilder("$.paths['" + path + "']." + method);
        for (String key : keys) {
            jsonPath.append("['").append(key).append("']");
        }
        return docs.read(jsonPath.toString());
    }

    private List<String> responseCodes(String path, String method) {
        Map<String, Object> responses = docs.read("$.paths['" + path + "']." + method + ".responses");
        return List.copyOf(responses.keySet());
    }

    private String description(String path, String method, String status) {
        return (String) operation(path, method, "responses", status, "description");
    }

    private List<String> parameterNames(String path, String method) {
        return docs.read("$.paths['" + path + "']." + method + ".parameters[*].name");
    }

    // 미디어 타입 키(*/* 또는 application/json)와 무관하게 content 아래 스키마를 모은다.
    private List<String> contentSchemaRefs(String path, String method, String status) {
        return docs.read("$.paths['" + path + "']." + method + ".responses['" + status + "'].content.*.schema['$ref']");
    }

    private Map<String, Object> contentSchema(String path, String method, String status) {
        List<Map<String, Object>> schemas =
                docs.read("$.paths['" + path + "']." + method + ".responses['" + status + "'].content.*.schema");
        assertThat(schemas).as("%s %s %s의 content 스키마", method, path, status).isNotEmpty();
        return schemas.getFirst();
    }

    private Map<String, Object> schema(String name) {
        Map<String, Object> schema = docs.read("$.components.schemas['" + name + "']");
        assertThat(schema).as("components.schemas.%s", name).isNotNull();
        return schema;
    }

    private Map<String, Object> resolve(Map<String, Object> schema) {
        String ref = ref(schema);
        return ref == null ? schema : schema(ref.substring(SCHEMA_PREFIX.length()));
    }

    private static String ref(Map<String, Object> schema) {
        return (String) schema.get("$ref");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> properties(Map<String, Object> schema) {
        return (Map<String, Object>) schema.get("properties");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> property(Map<String, Object> schema, String name) {
        return (Map<String, Object>) properties(schema).get(name);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> itemsOf(Map<String, Object> arraySchema) {
        return (Map<String, Object>) arraySchema.get("items");
    }

    @SuppressWarnings("unchecked")
    private static List<String> requiredOf(Map<String, Object> schema) {
        return (List<String>) schema.get("required");
    }
}
