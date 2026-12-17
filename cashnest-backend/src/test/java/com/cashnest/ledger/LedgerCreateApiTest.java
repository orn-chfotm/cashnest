package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;

/** L1, L3, L4, L5: POST /api/ledgers response, normalization, decimal amount, category checks. */
class LedgerCreateApiTest extends LedgerApiTestSupport {

    /** L1: every field of LedgerResponse, tags sorted by name, nothing else in the body. */
    @Test
    void createsALedgerAndReturnsTheFullResponse() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        ResultActions result = postLedger(member, Body.valid(category).json());

        result.andExpect(status().isCreated());
        long id = ledgerIdsOf(member.id()).get(0);
        result.andExpect(content().json(
                ledgerJson(id, "EXPENSE", 12000, "2026-12-01", category, "식비", "#F97316", "UTENSILS", "점심", "카드",
                        tagsJson(tagIdOf(member.id(), "점심"), "점심", tagIdOf(member.id(), "회사"), "회사")),
                JsonCompareMode.STRICT));
        assertThat(ledgerRowsOf(member.id())).containsExactly("EXPENSE|12000|2026-12-01|점심|카드|" + category);
        assertThat(linkedTagNames(id)).containsExactly("점심", "회사");
    }

    /** L1: an INCOME ledger shows the INCOME category's current name, color and icon code. */
    @Test
    void incomeLedgerResponseCarriesTheCategoryValues() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "INCOME", "월급");
        String body = Body.valid(category).withText("type", "INCOME").with("amount", "3000000")
                .withText("ledgerDate", "2026-12-25").withText("memo", "급여").withText("paymentMethod", "계좌이체")
                .with("tags", Body.tags("월급날")).json();

        ResultActions result = postLedger(member, body);

        result.andExpect(status().isCreated());
        result.andExpect(content().json(ledgerJson(ledgerIdsOf(member.id()).get(0), "INCOME", 3000000, "2026-12-25",
                category, "월급", "#3B82F6", "WALLET", "급여", "계좌이체",
                tagsJson(tagIdOf(member.id(), "월급날"), "월급날")), JsonCompareMode.STRICT));
    }

    /** L1: without memo, payment method and tags the body has null, null and an empty array. */
    @Test
    void optionalFieldsAreNullAndTagsAreAnEmptyArray() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "교통");
        String body = Body.valid(category).without("memo").without("paymentMethod").without("tags").json();

        ResultActions result = postLedger(member, body);

        result.andExpect(status().isCreated());
        result.andExpect(content().json(ledgerJson(ledgerIdsOf(member.id()).get(0), "EXPENSE", 12000, "2026-12-01",
                category, "교통", "#3B82F6", "BUS", null, null, "[]"), JsonCompareMode.STRICT));
        assertThat(ledgerRowsOf(member.id())).containsExactly("EXPENSE|12000|2026-12-01|<null>|<null>|" + category);
    }

    /** L3: leading and trailing spaces are removed (stored and returned). */
    @Test
    void memoAndPaymentMethodAreTrimmed() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        String body = Body.valid(category).withText("memo", "  점심 식사  ").withText("paymentMethod", " 현금 ")
                .without("tags").json();

        ResultActions result = postLedger(member, body);

        result.andExpect(status().isCreated());
        result.andExpect(content().json(ledgerJson(ledgerIdsOf(member.id()).get(0), "EXPENSE", 12000, "2026-12-01",
                category, "식비", "#F97316", "UTENSILS", "점심 식사", "현금", "[]"), JsonCompareMode.STRICT));
        assertThat(ledgerRowsOf(member.id())).containsExactly("EXPENSE|12000|2026-12-01|점심 식사|현금|" + category);
    }

    /** L3: blank or empty text becomes null (stored and returned). */
    @Test
    void blankMemoAndPaymentMethodBecomeNull() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        String body = Body.valid(category).withText("memo", "   ").withText("paymentMethod", "").without("tags").json();

        ResultActions result = postLedger(member, body);

        result.andExpect(status().isCreated());
        result.andExpect(content().json(ledgerJson(ledgerIdsOf(member.id()).get(0), "EXPENSE", 12000, "2026-12-01",
                category, "식비", "#F97316", "UTENSILS", null, null, "[]"), JsonCompareMode.STRICT));
        assertThat(ledgerRowsOf(member.id())).containsExactly("EXPENSE|12000|2026-12-01|<null>|<null>|" + category);
    }

    /** L4: a decimal amount is rejected (400) and no row is stored, so it is not cut to an integer. */
    @Test
    void decimalAmountIsRejectedAndNothingIsStored() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        postLedger(member, Body.valid(category).with("amount", "12000.5").json())
                .andExpect(status().isBadRequest());
        postLedger(member, Body.valid(category).with("amount", "12000.0").json())
                .andExpect(status().isBadRequest());

        assertThat(ledgerCountOf(member.id())).isZero();
        assertThat(tagCountOf(member.id())).isZero();
    }

    /** L4: an enum value outside the two types is a body reading error, BAD_REQUEST without details. */
    @Test
    void unknownTypeIsBadRequest() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        postLedger(member, Body.valid(category).withText("type", "SAVING").json())
                .andExpect(status().isBadRequest())
                .andExpect(content().json(BAD_REQUEST_BODY, JsonCompareMode.STRICT));

        assertThat(ledgerCountOf(member.id())).isZero();
    }

    /** L5: a category id that does not exist is 404 CATEGORY_NOT_FOUND and nothing is created. */
    @Test
    void missingCategoryIsNotFound() throws Exception {
        Member member = newMember();

        postLedger(member, Body.valid(999_999_999L).json())
                .andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(ledgerCountOf(member.id())).isZero();
        assertThat(tagCountOf(member.id())).isZero();
    }

    /** L5: a category of another member is the same 404 CATEGORY_NOT_FOUND. */
    @Test
    void categoryOfAnotherMemberIsNotFound() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long othersCategory = idOf(other.id(), "EXPENSE", "식비");

        postLedger(member, Body.valid(othersCategory).json())
                .andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(ledgerCountOf(member.id())).isZero();
        assertThat(ledgerCountOf(other.id())).isZero();
        assertThat(tagCountOf(member.id())).isZero();
    }

    /** L5: an INCOME ledger with an EXPENSE category, and the reverse, are 400 LEDGER_CATEGORY_TYPE_MISMATCH. */
    @Test
    void typeDifferentFromTheCategoryTypeIsRejected() throws Exception {
        Member member = newMember();
        long expenseCategory = idOf(member.id(), "EXPENSE", "식비");
        long incomeCategory = idOf(member.id(), "INCOME", "월급");

        postLedger(member, Body.valid(expenseCategory).withText("type", "INCOME").json())
                .andExpect(status().isBadRequest())
                .andExpect(content().json(LEDGER_CATEGORY_TYPE_MISMATCH_BODY, JsonCompareMode.STRICT));
        postLedger(member, Body.valid(incomeCategory).json())
                .andExpect(status().isBadRequest())
                .andExpect(content().json(LEDGER_CATEGORY_TYPE_MISMATCH_BODY, JsonCompareMode.STRICT));

        assertThat(ledgerCountOf(member.id())).isZero();
        assertThat(tagCountOf(member.id())).isZero();
    }

    /** L5: the owner check comes first, so another member's category of a different type is still 404. */
    @Test
    void anotherMembersCategoryIsNotFoundEvenWhenTheTypeDiffers() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long othersIncome = idOf(other.id(), "INCOME", "월급");

        postLedger(member, Body.valid(othersIncome).json())
                .andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));
    }
}
