package com.cashnest.ledger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Helpers of the ledger search and tag autocomplete tests: GET requests with raw query values and JSON readers. */
public abstract class LedgerSearchTestSupport extends LedgerApiTestSupport {

    /** GET /api/ledgers with the query given as alternating name and raw (not encoded) value arguments. */
    protected ResultActions getLedgers(Member member, String... nameAndValuePairs) throws Exception {
        return perform("/api/ledgers", member, nameAndValuePairs);
    }

    /** GET /api/tags with the query given as alternating name and raw (not encoded) value arguments. */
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

    /** A ledger of the member (category 식비, EXPENSE 1000 won, 2026-12-01) for a fixture that needs only a link. */
    protected long insertPlainLedger(Member member) {
        return insertLedger(member.id(), idOf(member.id(), "EXPENSE", "식비"), "EXPENSE", 1000, "2026-12-01", "기본",
                null);
    }

    /** Links the tag to a new ledger of the member, created at {@code createdAtEpoch} seconds. */
    protected void useTag(Member member, long tagId, long createdAtEpoch) {
        insertLink(insertPlainLedger(member), tagId, createdAtEpoch);
    }
}
