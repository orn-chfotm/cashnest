package com.cashnest.ledger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;

/** 데이터 모델 4절 삭제 필수 테스트 (3)(건수 부분)과 (10): GET /api/categories/{id}/ledger-count. */
class CategoryLedgerCountApiTest extends LedgerApiTestSupport {

    private ResultActions getCount(Member member, long categoryId) throws Exception {
        return send(get("/api/categories/" + categoryId + "/ledger-count"), member, false, null);
    }

    private static String countBody(long count) {
        return "{\"data\":{\"ledgerCount\":" + count + "}}";
    }

    /** (10): 그 카테고리의 내 거래만 세고, 다른 카테고리나 다른 사용자의 거래는 세지 않는다. */
    @Test
    void countsMyLedgersOfTheCategoryOnly() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long food = idOf(member.id(), "EXPENSE", "식비");
        long bus = idOf(member.id(), "EXPENSE", "교통");
        for (int i = 0; i < 3; i++) {
            insertLedger(member.id(), food, "EXPENSE", 1000 + i, "2026-12-01", null, null);
        }
        insertLedger(member.id(), bus, "EXPENSE", 500, "2026-12-02", null, null);
        insertLedger(other.id(), idOf(other.id(), "EXPENSE", "식비"), "EXPENSE", 700, "2026-12-03", null, null);

        getCount(member, food).andExpect(status().isOk())
                .andExpect(content().json(countBody(3), JsonCompareMode.STRICT));
        getCount(member, bus).andExpect(status().isOk())
                .andExpect(content().json(countBody(1), JsonCompareMode.STRICT));
    }

    @Test
    void categoryWithoutLedgersCountsZero() throws Exception {
        Member member = newMember();

        getCount(member, idOf(member.id(), "EXPENSE", "식비")).andExpect(status().isOk())
                .andExpect(content().json(countBody(0), JsonCompareMode.STRICT));
    }

    /** (3): 다른 사용자의 카테고리와 없는 id는 404 CATEGORY_NOT_FOUND이다. */
    @Test
    void anotherMembersOrUnknownCategoryIsNotFound() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long otherFood = idOf(other.id(), "EXPENSE", "식비");
        insertLedger(other.id(), otherFood, "EXPENSE", 700, "2026-12-03", null, null);

        getCount(member, otherFood).andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));
        getCount(member, 999_999_999L).andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void missingAccessTokenReturnsUnauthorized() throws Exception {
        Member member = newMember();

        getCount(null, idOf(member.id(), "EXPENSE", "식비")).andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }
}
