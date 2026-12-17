package com.cashnest.ledger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.cashnest.category.CategoryApiTestSupport;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Shared helpers of the ledger API tests. Fixtures (ledgers, tags, links) are written with JDBC, so a test of one API
 * does not depend on another API. Every test creates its own member.
 */
@TestPropertySource(properties =
        "spring.jpa.properties.hibernate.session_factory.statement_inspector=com.cashnest.ledger.LedgerSqlHook")
public abstract class LedgerApiTestSupport extends CategoryApiTestSupport {

    protected static final String LEDGER_NOT_FOUND_BODY = """
            {"code":"LEDGER_NOT_FOUND","message":"거래를 찾을 수 없습니다.","details":[]}""";
    protected static final String LEDGER_CATEGORY_TYPE_MISMATCH_BODY = """
            {"code":"LEDGER_CATEGORY_TYPE_MISMATCH","message":"거래 유형과 카테고리 유형이 다릅니다.","details":[]}""";

    /** 2020-01-01T00:00:00Z, the created_at of fixture links that a PUT must keep. */
    protected static final long OLD_LINK_EPOCH = 1577836800L;

    @AfterEach
    void disarmSqlHook() {
        LedgerSqlHook.disarm();
    }

    /** Request body builder: values are raw JSON, so a test can send null, a number, or a wrong type. */
    protected static final class Body {

        private final Map<String, String> fields = new LinkedHashMap<>();

        /** A valid EXPENSE request: 12000 won, 2026-12-01, memo, payment method, tags 점심 and 회사. */
        static Body valid(long categoryId) {
            return new Body()
                    .with("type", quote("EXPENSE"))
                    .with("categoryId", String.valueOf(categoryId))
                    .with("amount", "12000")
                    .with("ledgerDate", quote("2026-12-01"))
                    .with("memo", quote("점심"))
                    .with("paymentMethod", quote("카드"))
                    .with("tags", tags("점심", "회사"));
        }

        static String tags(String... names) {
            List<String> quoted = new ArrayList<>();
            for (String name : names) {
                quoted.add(quote(name));
            }
            return "[" + String.join(",", quoted) + "]";
        }

        Body with(String key, String rawJson) {
            fields.put(key, rawJson);
            return this;
        }

        Body withText(String key, String text) {
            return with(key, quote(text));
        }

        Body without(String key) {
            fields.remove(key);
            return this;
        }

        String json() {
            List<String> parts = new ArrayList<>();
            fields.forEach((key, value) -> parts.add(quote(key) + ":" + value));
            return "{" + String.join(",", parts) + "}";
        }
    }

    // ---- requests

    private static MockHttpServletRequestBuilder authorize(MockHttpServletRequestBuilder request, Member member,
                                                           boolean csrf) {
        if (csrf) {
            request.cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN)).header("X-XSRF-TOKEN", CSRF_TOKEN);
        }
        if (member != null) {
            request.cookie(member.accessToken());
        }
        return request;
    }

    /** Sends the request with the member's access token and, for POST, PUT and DELETE, a matching CSRF pair. */
    protected ResultActions send(MockHttpServletRequestBuilder request, Member member, boolean csrf, String body)
            throws Exception {
        authorize(request, member, csrf);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    protected ResultActions postLedger(Member member, String body) throws Exception {
        return send(post("/api/ledgers"), member, true, body);
    }

    protected ResultActions putLedger(Member member, long id, String body) throws Exception {
        return send(put("/api/ledgers/" + id), member, true, body);
    }

    protected ResultActions deleteLedger(Member member, long id) throws Exception {
        return send(delete("/api/ledgers/" + id), member, true, null);
    }

    protected ResultActions getLedger(Member member, long id) throws Exception {
        return send(get("/api/ledgers/" + id), member, false, null);
    }

    // ---- fixtures

    protected long insertLedger(long userId, long categoryId, String type, long amount, String date, String memo,
                                String paymentMethod) {
        return jdbc.queryForObject("""
                INSERT INTO ledgers (user_id, category_id, type, amount, ledger_date, memo, payment_method,
                                     created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, now(), now()) RETURNING id
                """, Long.class, userId, categoryId, type, amount, LocalDate.parse(date), memo, paymentMethod);
    }

    protected long insertTag(long userId, String name) {
        return jdbc.queryForObject("""
                INSERT INTO tags (user_id, name, created_at, updated_at)
                VALUES (?, ?, now(), now()) RETURNING id
                """, Long.class, userId, name);
    }

    /** A ledger_tags row whose created_at is {@code createdAtEpoch} seconds. */
    protected long insertLink(long ledgerId, long tagId, long createdAtEpoch) {
        return jdbc.queryForObject("""
                INSERT INTO ledger_tags (ledger_id, tag_id, created_at, updated_at)
                VALUES (?, ?, to_timestamp(?), to_timestamp(?)) RETURNING id
                """, Long.class, ledgerId, tagId, createdAtEpoch, createdAtEpoch);
    }

    // ---- reads

    /** Ledger rows as "TYPE|amount|date|memo|payment_method|category_id", null as {@code <null>}, ordered by id. */
    protected List<String> ledgerRowsOf(long userId) {
        return jdbc.queryForList("""
                SELECT type || '|' || amount || '|' || ledger_date || '|' || coalesce(memo, '<null>') || '|'
                       || coalesce(payment_method, '<null>') || '|' || category_id
                FROM ledgers WHERE user_id = ? ORDER BY id
                """, String.class, userId);
    }

    protected List<Long> ledgerIdsOf(long userId) {
        return jdbc.queryForList("SELECT id FROM ledgers WHERE user_id = ? ORDER BY id", Long.class, userId);
    }

    protected int ledgerCountOf(long userId) {
        return jdbc.queryForObject("SELECT count(*) FROM ledgers WHERE user_id = ?", Integer.class, userId);
    }

    /** Tag names of the member in code-unit order (collation C), so a test does not depend on the DB locale. */
    protected List<String> tagNamesOf(long userId) {
        return jdbc.queryForList("SELECT name FROM tags WHERE user_id = ? ORDER BY name COLLATE \"C\"",
                String.class, userId);
    }

    protected int tagCountOf(long userId) {
        return jdbc.queryForObject("SELECT count(*) FROM tags WHERE user_id = ?", Integer.class, userId);
    }

    protected long tagIdOf(long userId, String name) {
        return jdbc.queryForObject("SELECT id FROM tags WHERE user_id = ? AND name = ?", Long.class, userId, name);
    }

    /** Names of the tags linked to the ledger, in code-unit order. */
    protected List<String> linkedTagNames(long ledgerId) {
        return jdbc.queryForList("""
                SELECT t.name FROM ledger_tags lt JOIN tags t ON t.id = lt.tag_id
                WHERE lt.ledger_id = ? ORDER BY t.name COLLATE "C"
                """, String.class, ledgerId);
    }

    /** Links of the ledger as tag_id to "link id|created_at epoch seconds". */
    protected Map<Long, String> linksOf(long ledgerId) {
        Map<Long, String> links = new LinkedHashMap<>();
        jdbc.query("""
                SELECT tag_id, id || '|' || extract(epoch FROM created_at)::bigint AS link
                FROM ledger_tags WHERE ledger_id = ? ORDER BY tag_id
                """, rs -> {
            links.put(rs.getLong("tag_id"), rs.getString("link"));
        }, ledgerId);
        return links;
    }

    protected int linkCountOf(long ledgerId) {
        return jdbc.queryForObject("SELECT count(*) FROM ledger_tags WHERE ledger_id = ?", Integer.class, ledgerId);
    }

    // ---- expected JSON

    /** {@code { "data": LedgerResponse }} with literal field values. */
    protected static String ledgerJson(long id, String type, long amount, String date, long categoryId,
                                       String categoryName, String color, String icon, String memo,
                                       String paymentMethod, String tagsJson) {
        return "{\"data\":" + ledgerItemJson(id, type, amount, date, categoryId, categoryName, color, icon, memo,
                paymentMethod, tagsJson) + "}";
    }

    protected static String ledgerItemJson(long id, String type, long amount, String date, long categoryId,
                                           String categoryName, String color, String icon, String memo,
                                           String paymentMethod, String tagsJson) {
        return "{\"id\":" + id + ",\"type\":" + quote(type) + ",\"amount\":" + amount
                + ",\"ledgerDate\":" + quote(date) + ",\"categoryId\":" + categoryId
                + ",\"categoryName\":" + quote(categoryName) + ",\"categoryColor\":" + quote(color)
                + ",\"categoryIcon\":" + quote(icon) + ",\"memo\":" + quote(memo)
                + ",\"paymentMethod\":" + quote(paymentMethod) + ",\"tags\":" + tagsJson + "}";
    }

    /** Tag array JSON from alternating id and name arguments. */
    protected static String tagsJson(Object... idAndNamePairs) {
        List<String> items = new ArrayList<>();
        for (int i = 0; i < idAndNamePairs.length; i += 2) {
            items.add("{\"id\":" + idAndNamePairs[i] + ",\"name\":" + quote((String) idAndNamePairs[i + 1]) + "}");
        }
        return "[" + String.join(",", items) + "]";
    }
}
