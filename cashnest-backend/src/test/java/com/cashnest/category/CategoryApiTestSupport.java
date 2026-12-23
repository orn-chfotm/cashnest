package com.cashnest.category;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.cashnest.support.ApiTestSupport;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 카테고리 API 테스트의 공용 도우미. 행은 "TYPE|name|COLOR|ICON|sort_order" 리터럴로 쓴다. */
public abstract class CategoryApiTestSupport extends ApiTestSupport {

    /** 데이터 모델 4절의 기본 목록: EXPENSE 12개 다음 INCOME 5개, sort_order 순(글자 그대로 옮김). */
    protected static final List<String> DEFAULT_ROWS = List.of(
            "EXPENSE|식비|#F97316|UTENSILS|1",
            "EXPENSE|카페·간식|#EAB308|COFFEE|2",
            "EXPENSE|교통|#3B82F6|BUS|3",
            "EXPENSE|주거·통신|#14B8A6|HOUSE|4",
            "EXPENSE|생활용품|#84CC16|SHOPPING_BASKET|5",
            "EXPENSE|의료·건강|#EF4444|HEART_PULSE|6",
            "EXPENSE|문화·여가|#A855F7|CLAPPERBOARD|7",
            "EXPENSE|쇼핑|#EC4899|SHOPPING_BAG|8",
            "EXPENSE|교육|#6366F1|BOOK_OPEN|9",
            "EXPENSE|경조사|#0EA5E9|GIFT|10",
            "EXPENSE|저축|#22C55E|PIGGY_BANK|11",
            "EXPENSE|기타|#6B7280|ELLIPSIS|12",
            "INCOME|월급|#3B82F6|WALLET|1",
            "INCOME|부수입|#14B8A6|BRIEFCASE|2",
            "INCOME|용돈|#EC4899|HAND_COINS|3",
            "INCOME|금융수입|#22C55E|LANDMARK|4",
            "INCOME|기타|#6B7280|ELLIPSIS|5");

    protected static final String CATEGORY_NOT_FOUND_BODY = """
            {"code":"CATEGORY_NOT_FOUND","message":"카테고리를 찾을 수 없습니다.","details":[]}""";
    protected static final String CATEGORY_IN_USE_BODY = """
            {"code":"CATEGORY_IN_USE","message":"이 카테고리를 쓰는 거래가 있습니다. 거래를 옮기거나 함께 삭제해주세요.","details":[]}""";
    protected static final String CATEGORY_LAST_IN_TYPE_BODY = """
            {"code":"CATEGORY_LAST_IN_TYPE","message":"유형마다 카테고리가 하나 이상 있어야 합니다.","details":[]}""";
    protected static final String BAD_REQUEST_BODY = """
            {"code":"BAD_REQUEST","message":"잘못된 요청입니다.","details":[]}""";

    /** 가입하고 로그인한 사용자. */
    protected record Member(long id, String email, Cookie accessToken) {
    }

    protected Member newMember() throws Exception {
        String email = uniqueEmail();
        long id = signupAndGetId(email);
        return new Member(id, email, cookieOf(loginOk(email), "access_token"));
    }

    protected static String invalidInputBody(String field, String reason) {
        return "{\"code\":\"INVALID_INPUT\",\"message\":\"입력값을 확인해주세요.\",\"details\":[{\"field\":"
                + quote(field) + ",\"reason\":" + quote(reason) + "}]}";
    }

    /** CSRF 쿠키와 헤더를 실은 요청. 인증할 사용자를 넘기고, 인증하지 않으려면 null을 넘긴다. */
    private static MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder request, Member member) {
        request.cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN)).header("X-XSRF-TOKEN", CSRF_TOKEN);
        if (member != null) {
            request.cookie(member.accessToken());
        }
        return request;
    }

    protected ResultActions getCategories(Member member, String query) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/categories" + query);
        if (member != null) {
            request.cookie(member.accessToken());
        }
        return mockMvc.perform(request);
    }

    protected ResultActions postCategory(Member member, String body) throws Exception {
        return mockMvc.perform(withCsrf(post("/api/categories"), member)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected ResultActions putCategory(Member member, long id, String body) throws Exception {
        return mockMvc.perform(withCsrf(put("/api/categories/" + id), member)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected ResultActions deleteCategory(Member member, long id) throws Exception {
        return mockMvc.perform(withCsrf(delete("/api/categories/" + id), member));
    }

    /** access token은 있지만 CSRF 쿠키와 헤더는 없는 DELETE, PUT 또는 POST. */
    protected ResultActions withoutCsrf(MockHttpServletRequestBuilder request, Member member) throws Exception {
        return mockMvc.perform(request.cookie(member.accessToken())
                .contentType(MediaType.APPLICATION_JSON).content(validCreateBody()));
    }

    protected static String createBody(String type, String name, String color, String icon) {
        return "{\"type\":" + quote(type) + ",\"name\":" + quote(name)
                + ",\"color\":" + quote(color) + ",\"icon\":" + quote(icon) + "}";
    }

    protected static String updateBody(String name, String color, String icon) {
        return "{\"name\":" + quote(name) + ",\"color\":" + quote(color) + ",\"icon\":" + quote(icon) + "}";
    }

    protected static String validCreateBody() {
        return createBody("EXPENSE", "배달", "#EF4444", "PIZZA");
    }

    /** 사용자의 행을 "TYPE|name|COLOR|ICON|sort_order" 형태로 type, sort_order, id 순으로 정렬한 것. */
    protected List<String> rowsOf(long userId) {
        return jdbc.queryForList("""
                SELECT type || '|' || name || '|' || color || '|' || icon || '|' || sort_order
                FROM categories WHERE user_id = ? ORDER BY type, sort_order, id
                """, String.class, userId);
    }

    protected List<Long> idsOf(long userId, String type) {
        return jdbc.queryForList(
                "SELECT id FROM categories WHERE user_id = ? AND type = ? ORDER BY sort_order, id",
                Long.class, userId, type);
    }

    protected int countOf(long userId) {
        return jdbc.queryForObject("SELECT count(*) FROM categories WHERE user_id = ?", Integer.class, userId);
    }

    protected long idOf(long userId, String type, String name) {
        return jdbc.queryForObject("SELECT id FROM categories WHERE user_id = ? AND type = ? AND name = ? "
                + "ORDER BY sort_order, id LIMIT 1", Long.class, userId, type, name);
    }

    protected long insertRow(long userId, String type, String name, String color, String icon, int sortOrder) {
        return jdbc.queryForObject("""
                INSERT INTO categories (user_id, type, name, color, icon, sort_order, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, now(), now()) RETURNING id
                """, Long.class, userId, type, name, color, icon, sortOrder);
    }

    /** 해당 유형의 행 중 sort_order가 가장 낮은 {@code keep}개만 남겨, 테스트가 마지막 하나가 남은 경우를 다룰 수 있게 한다. */
    protected void keepOnly(long userId, String type, int keep) {
        List<Long> ids = idsOf(userId, type);
        for (Long id : ids.subList(keep, ids.size())) {
            jdbc.update("DELETE FROM categories WHERE id = ?", id);
        }
    }

    /** id(동적)와 행(리터럴 "TYPE|name|COLOR|ICON|sort")으로 만든 목록 응답의 기대 JSON 배열. */
    protected static String listJson(List<Long> ids, List<String> rows) {
        List<String> items = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            String[] p = rows.get(i).split("\\|");
            items.add(itemJson(ids.get(i), p[0], p[1], p[2], p[3]));
        }
        return "{\"data\":[" + String.join(",", items) + "]}";
    }

    protected static String itemJson(long id, String type, String name, String color, String icon) {
        return "{\"id\":" + id + ",\"type\":" + quote(type) + ",\"name\":" + quote(name)
                + ",\"color\":" + quote(color) + ",\"icon\":" + quote(icon) + "}";
    }
}
