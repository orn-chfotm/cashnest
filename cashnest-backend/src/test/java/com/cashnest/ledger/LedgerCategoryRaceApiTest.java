package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;

/**
 * L7 (PL decision on how to imitate the race): {@link LedgerSqlHook} deletes the category on another connection right
 * before the ledger INSERT or UPDATE statement runs. The service already found the category, so only the database
 * foreign key {@code fk_ledgers_category} catches it. The service must flush there and answer 404 CATEGORY_NOT_FOUND.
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
