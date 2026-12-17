package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;

/** L6: GET, PUT and DELETE of one ledger, including other members' and missing ledgers. */
class LedgerCrudApiTest extends LedgerApiTestSupport {

    @Test
    void getReturnsTheLedgerWithItsCategoryAndSortedTags() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "카페·간식");
        long ledger = insertLedger(member.id(), category, "EXPENSE", 4500, "2026-12-03", "라떼", null);
        long korean = insertTag(member.id(), "점심");
        long upper = insertTag(member.id(), "Lunch");
        long lower = insertTag(member.id(), "apple");
        insertLink(ledger, korean, OLD_LINK_EPOCH);
        insertLink(ledger, upper, OLD_LINK_EPOCH);
        insertLink(ledger, lower, OLD_LINK_EPOCH);

        getLedger(member, ledger).andExpect(status().isOk()).andExpect(content().json(
                ledgerJson(ledger, "EXPENSE", 4500, "2026-12-03", category, "카페·간식", "#EAB308", "COFFEE", "라떼", null,
                        tagsJson(upper, "Lunch", lower, "apple", korean, "점심")),
                JsonCompareMode.STRICT));
    }

    @Test
    void getOfAnotherMembersOrMissingLedgerIsNotFound() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long othersLedger = insertLedger(other.id(), idOf(other.id(), "EXPENSE", "식비"), "EXPENSE", 5000,
                "2026-11-30", "남의 것", null);

        getLedger(member, othersLedger).andExpect(status().isNotFound())
                .andExpect(content().json(LEDGER_NOT_FOUND_BODY, JsonCompareMode.STRICT));
        getLedger(member, 999_999_999L).andExpect(status().isNotFound())
                .andExpect(content().json(LEDGER_NOT_FOUND_BODY, JsonCompareMode.STRICT));
    }

    /** L6: PUT replaces everything, the type too (INCOME with an INCOME category), and tags are replaced. */
    @Test
    void putReplacesEveryField() throws Exception {
        Member member = newMember();
        long expense = idOf(member.id(), "EXPENSE", "식비");
        long income = idOf(member.id(), "INCOME", "부수입");
        long ledger = insertLedger(member.id(), expense, "EXPENSE", 5000, "2026-11-30", "원래", "현금");
        insertLink(ledger, insertTag(member.id(), "옛태그"), OLD_LINK_EPOCH);
        String body = Body.valid(income).withText("type", "INCOME").with("amount", "777")
                .withText("ledgerDate", "2026-12-24").withText("memo", "  수정  ").withText("paymentMethod", "")
                .with("tags", Body.tags("새태그")).json();

        var result = putLedger(member, ledger, body);

        result.andExpect(status().isOk());
        result.andExpect(content().json(ledgerJson(ledger, "INCOME", 777, "2026-12-24", income, "부수입", "#14B8A6",
                "BRIEFCASE", "수정", null, tagsJson(tagIdOf(member.id(), "새태그"), "새태그")), JsonCompareMode.STRICT));
        assertThat(ledgerRowsOf(member.id())).containsExactly("INCOME|777|2026-12-24|수정|<null>|" + income);
        assertThat(linkedTagNames(ledger)).containsExactly("새태그");
        assertThat(ledgerIdsOf(member.id())).containsExactly(ledger);
    }

    /** L6: changing the type without a matching category is 400 and the row stays. */
    @Test
    void putWithATypeThatDiffersFromTheCategoryTypeIsRejected() throws Exception {
        Member member = newMember();
        long expense = idOf(member.id(), "EXPENSE", "식비");
        long ledger = insertLedger(member.id(), expense, "EXPENSE", 5000, "2026-11-30", "원래", "현금");

        putLedger(member, ledger, Body.valid(expense).withText("type", "INCOME").json())
                .andExpect(status().isBadRequest())
                .andExpect(content().json(LEDGER_CATEGORY_TYPE_MISMATCH_BODY, JsonCompareMode.STRICT));

        assertThat(ledgerRowsOf(member.id())).containsExactly("EXPENSE|5000|2026-11-30|원래|현금|" + expense);
        assertThat(tagCountOf(member.id())).isZero();
    }

    /** L6: PUT with another member's category (or a missing one) is 404 CATEGORY_NOT_FOUND, the row stays. */
    @Test
    void putWithACategoryThatIsNotOwnedIsNotFound() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long expense = idOf(member.id(), "EXPENSE", "식비");
        long ledger = insertLedger(member.id(), expense, "EXPENSE", 5000, "2026-11-30", "원래", "현금");

        putLedger(member, ledger, Body.valid(idOf(other.id(), "EXPENSE", "식비")).json())
                .andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));
        putLedger(member, ledger, Body.valid(999_999_999L).json())
                .andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(ledgerRowsOf(member.id())).containsExactly("EXPENSE|5000|2026-11-30|원래|현금|" + expense);
        assertThat(tagCountOf(member.id())).isZero();
    }

    /** L6: another member's ledger and a missing ledger are 404 LEDGER_NOT_FOUND, and the other row is unchanged. */
    @Test
    void putOfAnotherMembersOrMissingLedgerIsNotFoundAndChangesNothing() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long ownCategory = idOf(member.id(), "EXPENSE", "식비");
        long othersCategory = idOf(other.id(), "EXPENSE", "식비");
        long othersLedger = insertLedger(other.id(), othersCategory, "EXPENSE", 5000, "2026-11-30", "남의 것", "현금");
        long othersTag = insertTag(other.id(), "남의태그");
        insertLink(othersLedger, othersTag, OLD_LINK_EPOCH);

        putLedger(member, othersLedger, Body.valid(ownCategory).json())
                .andExpect(status().isNotFound())
                .andExpect(content().json(LEDGER_NOT_FOUND_BODY, JsonCompareMode.STRICT));
        putLedger(member, 999_999_999L, Body.valid(ownCategory).json())
                .andExpect(status().isNotFound())
                .andExpect(content().json(LEDGER_NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(ledgerRowsOf(other.id())).containsExactly("EXPENSE|5000|2026-11-30|남의 것|현금|" + othersCategory);
        assertThat(linkedTagNames(othersLedger)).containsExactly("남의태그");
        assertThat(ledgerCountOf(member.id())).isZero();
        assertThat(tagCountOf(member.id())).isZero();
    }

    @Test
    void deleteRemovesTheLedger() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long ledger = insertLedger(member.id(), category, "EXPENSE", 5000, "2026-11-30", "원래", "현금");
        long kept = insertLedger(member.id(), category, "EXPENSE", 6000, "2026-11-29", "그대로", null);

        deleteLedger(member, ledger).andExpect(status().isNoContent()).andExpect(content().string(""));

        assertThat(ledgerIdsOf(member.id())).containsExactly(kept);
    }

    /** L6: after a delete, GET, PUT and a second DELETE are 404 LEDGER_NOT_FOUND. */
    @Test
    void deletedLedgerIsNotFoundForGetPutAndDelete() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long ledger = insertLedger(member.id(), category, "EXPENSE", 5000, "2026-11-30", "원래", "현금");
        deleteLedger(member, ledger).andExpect(status().isNoContent());

        getLedger(member, ledger).andExpect(status().isNotFound())
                .andExpect(content().json(LEDGER_NOT_FOUND_BODY, JsonCompareMode.STRICT));
        putLedger(member, ledger, Body.valid(category).json()).andExpect(status().isNotFound())
                .andExpect(content().json(LEDGER_NOT_FOUND_BODY, JsonCompareMode.STRICT));
        deleteLedger(member, ledger).andExpect(status().isNotFound())
                .andExpect(content().json(LEDGER_NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(ledgerCountOf(member.id())).isZero();
        assertThat(tagCountOf(member.id())).isZero();
    }

    @Test
    void deleteOfAnotherMembersOrMissingLedgerIsNotFoundAndChangesNothing() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long othersCategory = idOf(other.id(), "EXPENSE", "식비");
        long othersLedger = insertLedger(other.id(), othersCategory, "EXPENSE", 5000, "2026-11-30", "남의 것", "현금");
        insertLink(othersLedger, insertTag(other.id(), "남의태그"), OLD_LINK_EPOCH);

        deleteLedger(member, othersLedger).andExpect(status().isNotFound())
                .andExpect(content().json(LEDGER_NOT_FOUND_BODY, JsonCompareMode.STRICT));
        deleteLedger(member, 999_999_999L).andExpect(status().isNotFound())
                .andExpect(content().json(LEDGER_NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(ledgerRowsOf(other.id())).containsExactly("EXPENSE|5000|2026-11-30|남의 것|현금|" + othersCategory);
        assertThat(linkedTagNames(othersLedger)).containsExactly("남의태그");
    }
}
