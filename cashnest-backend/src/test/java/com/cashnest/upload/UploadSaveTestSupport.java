package com.cashnest.upload;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.ledger.LedgerSqlHook;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** 저장 API 테스트의 공용 도우미. 요청 본문은 값이 JSON 원문이라 null이나 잘못된 타입도 보낼 수 있다. */
@TestPropertySource(properties =
        "spring.jpa.properties.hibernate.session_factory.statement_inspector=com.cashnest.upload.UploadSqlRecorder")
abstract class UploadSaveTestSupport extends UploadTestSupport {

    protected static final String CATEGORY_NOT_FOUND_MESSAGE = "카테고리를 찾을 수 없습니다.";
    protected static final String TYPE_MISMATCH_MESSAGE = "거래 유형과 카테고리 유형이 다릅니다.";

    @AfterEach
    void disarmSqlHook() {
        LedgerSqlHook.disarm();
    }

    /** 올바른 지출 항목: 12000원, 2026-12-01, 점심, 카드. */
    protected static Map<String, String> item(long categoryId) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("type", quote("EXPENSE"));
        fields.put("categoryId", String.valueOf(categoryId));
        fields.put("amount", "12000");
        fields.put("ledgerDate", quote("2026-12-01"));
        fields.put("memo", quote("점심"));
        fields.put("paymentMethod", quote("카드"));
        return fields;
    }

    /** value가 null이면 그 필드를 뺀다. */
    protected static Map<String, String> with(Map<String, String> item, String field, String rawJson) {
        Map<String, String> copy = new LinkedHashMap<>(item);
        if (rawJson == null) {
            copy.remove(field);
        } else {
            copy.put(field, rawJson);
        }
        return copy;
    }

    protected static String json(Map<String, String> item) {
        List<String> parts = new ArrayList<>();
        item.forEach((key, value) -> parts.add(quote(key) + ":" + value));
        return "{" + String.join(",", parts) + "}";
    }

    protected static String body(List<Map<String, String>> items) {
        return "{\"items\":[" + String.join(",", items.stream().map(UploadSaveTestSupport::json).toList()) + "]}";
    }

    @SafeVarargs
    protected static String body(Map<String, String>... items) {
        return body(List.of(items));
    }

    protected ResultActions save(Member member, long uploadId, String requestBody) throws Exception {
        return mockMvc.perform(csrfPost("/api/uploads/" + uploadId + "/ledgers")
                .cookie(member.access())
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody));
    }

    protected static String responseBody(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    /** 상태, code, message를 확인하고 details를 "field|reason" 목록으로 돌려준다. */
    protected static List<String> errorDetails(ResultActions actions, int status, String code, String message)
            throws Exception {
        MvcResult result = actions.andReturn();
        String response = responseBody(result);
        assertThat(result.getResponse().getStatus()).as(response).isEqualTo(status);
        assertThat((String) JsonPath.read(response, "$.code")).isEqualTo(code);
        assertThat((String) JsonPath.read(response, "$.message")).isEqualTo(message);
        List<Map<String, String>> details = JsonPath.read(response, "$.details");
        return details.stream().map(detail -> detail.get("field") + "|" + detail.get("reason")).toList();
    }

    protected long categoryId(long userId, String type, String name) {
        return jdbc.queryForObject("SELECT id FROM categories WHERE user_id = ? AND type = ? AND name = ?",
                Long.class, userId, type, name);
    }

    protected long foodOf(Member member) {
        return categoryId(member.id(), "EXPENSE", "식비");
    }

    protected int ledgerCount(long userId) {
        return jdbc.queryForObject("SELECT count(*) FROM ledgers WHERE user_id = ?", Integer.class, userId);
    }

    /** 거래 행을 "TYPE|amount|date|memo|payment_method|category_id"로, null은 {@code <null>}로 id 순서로 돌려준다. */
    protected List<String> ledgerRows(long userId) {
        return jdbc.queryForList("""
                SELECT type || '|' || amount || '|' || ledger_date || '|' || coalesce(memo, '<null>') || '|'
                       || coalesce(payment_method, '<null>') || '|' || category_id
                FROM ledgers WHERE user_id = ? ORDER BY id
                """, String.class, userId);
    }

    /** 오류 뒤의 상태: 거래가 없고 업로드 행(결과 포함)이 그대로다. */
    protected void assertNothingSaved(Member member, long uploadId, Map<String, Object> before) {
        assertThat(ledgerCount(member.id())).as("거래 수").isZero();
        assertThat(row(uploadId)).as("업로드 행").isEqualTo(before);
    }
}
