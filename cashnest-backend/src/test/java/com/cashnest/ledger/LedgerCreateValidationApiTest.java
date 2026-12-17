package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;

/** L2: DTO validation messages and boundaries of the create and update request (contract section 4). */
class LedgerCreateValidationApiTest extends LedgerApiTestSupport {

    private static final String DATE_RANGE_REASON = "거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다.";

    private void rejects(Member member, Body body, String field, String reason) throws Exception {
        postLedger(member, body.json())
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody(field, reason), JsonCompareMode.STRICT));
    }

    private void accepts(Member member, Body body) throws Exception {
        postLedger(member, body.json()).andExpect(status().isCreated());
    }

    @Test
    void requiredFieldsHaveTheirMessages() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        rejects(member, Body.valid(category).with("type", "null"), "type", "거래 유형을 선택해주세요.");
        rejects(member, Body.valid(category).without("type"), "type", "거래 유형을 선택해주세요.");
        rejects(member, Body.valid(category).with("categoryId", "null"), "categoryId", "카테고리를 선택해주세요.");
        rejects(member, Body.valid(category).without("categoryId"), "categoryId", "카테고리를 선택해주세요.");
        rejects(member, Body.valid(category).with("amount", "null"), "amount", "금액을 입력해주세요.");
        rejects(member, Body.valid(category).without("amount"), "amount", "금액을 입력해주세요.");
        rejects(member, Body.valid(category).with("ledgerDate", "null"), "ledgerDate", "거래일을 입력해주세요.");
        rejects(member, Body.valid(category).without("ledgerDate"), "ledgerDate", "거래일을 입력해주세요.");

        assertThat(ledgerCountOf(member.id())).isZero();
    }

    @Test
    void amountBoundaries() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        rejects(member, Body.valid(category).with("amount", "0"), "amount", "금액은 0원보다 커야 합니다.");
        rejects(member, Body.valid(category).with("amount", "-1"), "amount", "금액은 0원보다 커야 합니다.");
        rejects(member, Body.valid(category).with("amount", "10000000001"), "amount",
                "금액은 100억 원 이하로 입력해주세요.");
        assertThat(ledgerCountOf(member.id())).isZero();

        accepts(member, Body.valid(category).with("amount", "1"));
        accepts(member, Body.valid(category).with("amount", "10000000000"));

        assertThat(ledgerRowsOf(member.id())).containsExactly(
                "EXPENSE|1|2026-12-01|점심|카드|" + category, "EXPENSE|10000000000|2026-12-01|점심|카드|" + category);
    }

    /** The range message belongs to field ledgerDateInRange (the AssertTrue method isLedgerDateInRange). */
    @Test
    void ledgerDateRangeBoundaries() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        rejects(member, Body.valid(category).withText("ledgerDate", "1999-12-31"), "ledgerDateInRange",
                DATE_RANGE_REASON);
        rejects(member, Body.valid(category).withText("ledgerDate", "2100-01-01"), "ledgerDateInRange",
                DATE_RANGE_REASON);
        assertThat(ledgerCountOf(member.id())).isZero();

        accepts(member, Body.valid(category).withText("ledgerDate", "2000-01-01"));
        accepts(member, Body.valid(category).withText("ledgerDate", "2099-12-31"));
        accepts(member, Body.valid(category).withText("ledgerDate", "2050-06-15")); // a future date inside the range

        assertThat(ledgerCountOf(member.id())).isEqualTo(3);
    }

    @Test
    void memoLengthBoundaryIsCheckedAfterTrimming() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        rejects(member, Body.valid(category).withText("memo", "가".repeat(201)), "memo",
                "메모는 200자 이하로 입력해주세요.");
        assertThat(ledgerCountOf(member.id())).isZero();

        accepts(member, Body.valid(category).withText("memo", "가".repeat(200)));
        accepts(member, Body.valid(category).withText("memo", " " + "가".repeat(200) + " ")); // 202 chars, 200 trimmed

        assertThat(ledgerRowsOf(member.id())).containsExactly(
                "EXPENSE|12000|2026-12-01|" + "가".repeat(200) + "|카드|" + category,
                "EXPENSE|12000|2026-12-01|" + "가".repeat(200) + "|카드|" + category);
    }

    @Test
    void paymentMethodLengthBoundaryIsCheckedAfterTrimming() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        rejects(member, Body.valid(category).withText("paymentMethod", "가".repeat(31)), "paymentMethod",
                "결제수단은 30자 이하로 입력해주세요.");
        assertThat(ledgerCountOf(member.id())).isZero();

        accepts(member, Body.valid(category).withText("paymentMethod", "가".repeat(30)));
        accepts(member, Body.valid(category).withText("paymentMethod", " " + "가".repeat(30) + " "));

        assertThat(ledgerCountOf(member.id())).isEqualTo(2);
    }

    /** The same rules apply to PUT (the request is the same as for create). */
    @Test
    void updateRequestIsValidatedTheSameWay() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long ledger = insertLedger(member.id(), category, "EXPENSE", 5000, "2026-11-30", "원래", "현금");

        putLedger(member, ledger, Body.valid(category).with("amount", "0").json())
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("amount", "금액은 0원보다 커야 합니다."),
                        JsonCompareMode.STRICT));
        putLedger(member, ledger, Body.valid(category).withText("ledgerDate", "1999-12-31").json())
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("ledgerDateInRange", DATE_RANGE_REASON),
                        JsonCompareMode.STRICT));

        assertThat(ledgerRowsOf(member.id())).containsExactly("EXPENSE|5000|2026-11-30|원래|현금|" + category);
    }
}
