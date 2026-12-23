package com.cashnest.ledger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 거래 검색·태그 자동완성 테스트의 도우미: 쿼리 값 원문으로 보내는 GET 요청과 JSON 읽기. */
public abstract class LedgerSearchTestSupport extends LedgerApiTestSupport {

    /** 쿼리를 이름과 원문(인코딩하지 않은) 값 인자로 번갈아 받아 GET /api/ledgers를 호출한다. */
    protected ResultActions getLedgers(Member member, String... nameAndValuePairs) throws Exception {
        return perform("/api/ledgers", member, nameAndValuePairs);
    }

    /** 쿼리를 이름과 원문(인코딩하지 않은) 값 인자로 번갈아 받아 GET /api/tags를 호출한다. */
    protected ResultActions getTags(Member member, String... nameAndValuePairs) throws Exception {
        return perform("/api/tags", member, nameAndValuePairs);
    }

    private ResultActions perform(String path, Member member, String[] nameAndValuePairs) throws Exception {
        MockHttpServletRequestBuilder request = get(path);
        for (int i = 0; i < nameAndValuePairs.length; i += 2) {
            request.queryParam(nameAndValuePairs[i], nameAndValuePairs[i + 1]);
        }
        return send(request, member, false, null);
    }

    protected static String bodyOf(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    protected static List<Long> itemIds(ResultActions result) throws Exception {
        List<Number> ids = JsonPath.read(bodyOf(result), "$.data.items[*].id");
        return ids.stream().map(Number::longValue).toList();
    }

    protected static List<String> itemMemos(ResultActions result) throws Exception {
        return JsonPath.read(bodyOf(result), "$.data.items[*].memo");
    }

    protected static List<String> tagNames(ResultActions result) throws Exception {
        return JsonPath.read(bodyOf(result), "$.data[*].name");
    }

    /** 연결만 필요한 fixture를 위한 사용자의 거래(카테고리 식비, EXPENSE 1000원, 2026-12-01). */
    protected long insertPlainLedger(Member member) {
        return insertLedger(member.id(), idOf(member.id(), "EXPENSE", "식비"), "EXPENSE", 1000, "2026-12-01", "기본",
                null);
    }

    /** 태그를 사용자의 새 거래에 연결하며, 생성 시각은 {@code createdAtEpoch}초이다. */
    protected void useTag(Member member, long tagId, long createdAtEpoch) {
        insertLink(insertPlainLedger(member), tagId, createdAtEpoch);
    }
}
