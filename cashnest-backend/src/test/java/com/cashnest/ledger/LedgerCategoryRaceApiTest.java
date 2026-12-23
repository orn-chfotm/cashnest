package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;

/**
 * L7(경쟁 상황을 흉내 내는 방법은 PL 결정): {@link LedgerSqlHook}이 거래 INSERT 또는 UPDATE 문이 실행되기 직전에
 * 다른 연결에서 카테고리를 삭제한다. service는 이미 카테고리를 찾았으므로 데이터베이스 외래 키
 * {@code fk_ledgers_category}만 이를 잡아낸다. service는 거기서 flush하고 404 CATEGORY_NOT_FOUND로 응답해야 한다.
 */
class LedgerCategoryRaceApiTest extends LedgerApiTestSupport {

    private int categoryCount(long categoryId) {
        return jdbc.queryForObject("SELECT count(*) FROM categories WHERE id = ?", Integer.class, categoryId);
    }

    @Test
    void createAgainstACategoryDeletedMeanwhileIsNotFound() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        LedgerSqlHook.arm("insert into ledgers", () -> jdbc.update("DELETE FROM categories WHERE id = ?", category));

        postLedger(member, Body.valid(category).json())
                .andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(LedgerSqlHook.fired()).as("the category was deleted right before the INSERT").isTrue();
        assertThat(categoryCount(category)).isZero();
        assertThat(ledgerCountOf(member.id())).isZero();
        assertThat(tagCountOf(member.id())).isZero();
    }

    @Test
    void updateAgainstACategoryDeletedMeanwhileIsNotFoundAndKeepsTheLedger() throws Exception {
        Member member = newMember();
        long oldCategory = idOf(member.id(), "EXPENSE", "식비");
        long newCategory = idOf(member.id(), "EXPENSE", "교통");
        long ledger = insertLedger(member.id(), oldCategory, "EXPENSE", 5000, "2026-11-30", "원래", "현금");
        LedgerSqlHook.arm("update ledgers", () -> jdbc.update("DELETE FROM categories WHERE id = ?", newCategory));

        putLedger(member, ledger, Body.valid(newCategory).json())
                .andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(LedgerSqlHook.fired()).as("the category was deleted right before the UPDATE").isTrue();
        assertThat(categoryCount(newCategory)).isZero();
        assertThat(ledgerRowsOf(member.id())).containsExactly("EXPENSE|5000|2026-11-30|원래|현금|" + oldCategory);
        assertThat(tagCountOf(member.id())).isZero();
    }
}
