package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;

/** L1, L3, L4, L5: POST /api/ledgers의 응답, 정규화, 소수 금액, 카테고리 검사. */
class LedgerCreateApiTest extends LedgerApiTestSupport {

    /** L1: LedgerResponse의 모든 필드, 이름순으로 정렬된 태그, 본문에 그 밖의 것은 없다. */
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

    /** L1: INCOME 거래는 INCOME 카테고리의 현재 이름, 색상, 아이콘 코드를 보여 준다. */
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

    /** L1: 메모, 결제 수단, 태그가 없으면 본문은 null, null, 빈 배열이다. */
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

    /** L3: 앞뒤 공백은 제거된다(저장값과 응답 모두). */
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

    /** L3: 공백이거나 빈 문자열은 null이 된다(저장값과 응답 모두). */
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

    /** L4: 소수 금액은 거부되고(400) 행이 저장되지 않으므로 정수로 잘리지 않는다. */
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

    /** L4: 두 유형 밖의 enum 값은 본문 읽기 오류이며 details 없는 BAD_REQUEST이다. */
    @Test
    void unknownTypeIsBadRequest() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        postLedger(member, Body.valid(category).withText("type", "SAVING").json())
                .andExpect(status().isBadRequest())
                .andExpect(content().json(BAD_REQUEST_BODY, JsonCompareMode.STRICT));

        assertThat(ledgerCountOf(member.id())).isZero();
    }

    /** L5: 존재하지 않는 카테고리 id는 404 CATEGORY_NOT_FOUND이고 아무것도 만들어지지 않는다. */
    @Test
    void missingCategoryIsNotFound() throws Exception {
        Member member = newMember();

        postLedger(member, Body.valid(999_999_999L).json())
                .andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(ledgerCountOf(member.id())).isZero();
        assertThat(tagCountOf(member.id())).isZero();
    }

    /** L5: 다른 사용자의 카테고리도 같은 404 CATEGORY_NOT_FOUND이다. */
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

    /** L5: EXPENSE 카테고리의 INCOME 거래와 그 반대는 400 LEDGER_CATEGORY_TYPE_MISMATCH이다. */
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

    /** L5: 소유자 검사가 먼저이므로 유형이 다른 다른 사용자의 카테고리도 404이다. */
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
