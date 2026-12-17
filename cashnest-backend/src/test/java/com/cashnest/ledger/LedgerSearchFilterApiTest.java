package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;

/** Q1, Q2, Q3, Q7: GET /api/ledgers filters, keyword matching as literal text, ownership and 401. */
class LedgerSearchFilterApiTest extends LedgerSearchTestSupport {

    @Test
    void searchWithoutLoginIsUnauthorized() throws Exception {
        getLedgers(null).andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }

    /** Q1: the response is PageResponse in data; each item is a LedgerResponse with its tags in name order. */
    @Test
    void searchReturnsOnlyOwnLedgersAsAPageOfLedgerResponses() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long category = idOf(member.id(), "EXPENSE", "카페·간식");
        long ledger = insertLedger(member.id(), category, "EXPENSE", 4500, "2026-12-03", "라떼", "카드");
        long zebra = insertTag(member.id(), "zebra");
        long apple = insertTag(member.id(), "apple");
        insertLink(ledger, zebra, OLD_LINK_EPOCH);
        insertLink(ledger, apple, OLD_LINK_EPOCH);
        insertLedger(other.id(), idOf(other.id(), "EXPENSE", "식비"), "EXPENSE", 9000, "2026-12-03", "남의 것", null);

        getLedgers(member).andExpect(status().isOk()).andExpect(content().json(
                "{\"data\":{\"items\":[" + ledgerItemJson(ledger, "EXPENSE", 4500, "2026-12-03", category, "카페·간식",
                        "#EAB308", "COFFEE", "라떼", "카드", tagsJson(apple, "apple", zebra, "zebra"))
                        + "],\"page\":0,\"size\":20,\"totalElements\":1,\"totalPages\":1}}",
                JsonCompareMode.STRICT));
    }

    @Test
    void memberWithoutLedgersGetsAnEmptyPage() throws Exception {
        Member member = newMember();
        insertPlainLedger(newMember());

        getLedgers(member).andExpect(status().isOk()).andExpect(content().json(
                "{\"data\":{\"items\":[],\"page\":0,\"size\":20,\"totalElements\":0,\"totalPages\":0}}",
                JsonCompareMode.STRICT));
    }

    /** Q2: from and to are inclusive, and from = to returns that day only. */
    @Test
    void fromAndToAreInclusiveAndSameDayReturnsThatDayOnly() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        insertLedger(member.id(), category, "EXPENSE", 100, "2026-11-30", "전날", null);
        long first = insertLedger(member.id(), category, "EXPENSE", 200, "2026-12-01", "그날 1", null);
        long second = insertLedger(member.id(), category, "EXPENSE", 300, "2026-12-01", "그날 2", null);
        long third = insertLedger(member.id(), category, "EXPENSE", 400, "2026-12-02", "다음날", null);
        insertLedger(member.id(), category, "EXPENSE", 500, "2026-12-03", "그다음날", null);

        assertThat(itemIds(getLedgers(member, "from", "2026-12-01", "to", "2026-12-01")))
                .containsExactly(second, first);
        assertThat(itemIds(getLedgers(member, "from", "2026-12-01", "to", "2026-12-02")))
                .containsExactly(third, second, first);
        assertThat(itemMemos(getLedgers(member, "from", "2026-12-02"))).containsExactly("그다음날", "다음날");
        assertThat(itemMemos(getLedgers(member, "to", "2026-11-30"))).containsExactly("전날");
    }

    @Test
    void typeFilterReturnsOnlyThatType() throws Exception {
        Member member = newMember();
        long expense = insertLedger(member.id(), idOf(member.id(), "EXPENSE", "식비"), "EXPENSE", 100, "2026-12-01",
                "지출", null);
        long income = insertLedger(member.id(), idOf(member.id(), "INCOME", "월급"), "INCOME", 200, "2026-12-01",
                "수입", null);

        assertThat(itemIds(getLedgers(member, "type", "INCOME"))).containsExactly(income);
        assertThat(itemIds(getLedgers(member, "type", "EXPENSE"))).containsExactly(expense);
    }

    @Test
    void categoryFilterReturnsOnlyThatCategory() throws Exception {
        Member member = newMember();
        long food = idOf(member.id(), "EXPENSE", "식비");
        long traffic = idOf(member.id(), "EXPENSE", "교통");
        long inFood = insertLedger(member.id(), food, "EXPENSE", 100, "2026-12-01", "밥", null);
        insertLedger(member.id(), traffic, "EXPENSE", 200, "2026-12-01", "버스", null);

        assertThat(itemIds(getLedgers(member, "categoryId", String.valueOf(food)))).containsExactly(inFood);
    }

    @Test
    void tagFilterReturnsOnlyLedgersWithThatTag() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long tagged = insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-01", "태그 있음", null);
        long both = insertLedger(member.id(), category, "EXPENSE", 200, "2026-12-01", "태그 둘", null);
        insertLedger(member.id(), category, "EXPENSE", 300, "2026-12-01", "태그 없음", null);
        long lunch = insertTag(member.id(), "점심");
        long work = insertTag(member.id(), "회사");
        insertLink(tagged, lunch, OLD_LINK_EPOCH);
        insertLink(both, lunch, OLD_LINK_EPOCH);
        insertLink(both, work, OLD_LINK_EPOCH);

        assertThat(itemIds(getLedgers(member, "tagId", String.valueOf(lunch)))).containsExactly(both, tagged);
        assertThat(itemIds(getLedgers(member, "tagId", String.valueOf(work)))).containsExactly(both);
    }

    /** Q2: another member's categoryId or tagId is 200 with no items, never 404 and never their ledgers. */
    @Test
    void anotherMembersCategoryOrTagGivesAnEmptyPage() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long othersCategory = idOf(other.id(), "EXPENSE", "식비");
        long othersLedger = insertLedger(other.id(), othersCategory, "EXPENSE", 100, "2026-12-01", "남의 것", null);
        long othersTag = insertTag(other.id(), "점심");
        insertLink(othersLedger, othersTag, OLD_LINK_EPOCH);
        insertLedger(member.id(), idOf(member.id(), "EXPENSE", "식비"), "EXPENSE", 200, "2026-12-01", "내 것", null);

        getLedgers(member, "categoryId", String.valueOf(othersCategory)).andExpect(status().isOk())
                .andExpect(content().json(emptyPageJson(), JsonCompareMode.STRICT));
        getLedgers(member, "tagId", String.valueOf(othersTag)).andExpect(status().isOk())
                .andExpect(content().json(emptyPageJson(), JsonCompareMode.STRICT));
    }

    /** Q2: all conditions are ANDed. */
    @Test
    void conditionsAreCombinedWithAnd() throws Exception {
        Member member = newMember();
        long food = idOf(member.id(), "EXPENSE", "식비");
        long traffic = idOf(member.id(), "EXPENSE", "교통");
        long salary = idOf(member.id(), "INCOME", "월급");
        long lunch = insertTag(member.id(), "점심");
        long match = insertLedger(member.id(), food, "EXPENSE", 100, "2026-12-05", "Lunch Box", null);
        long wrongDate = insertLedger(member.id(), food, "EXPENSE", 100, "2026-11-05", "Lunch Box", null);
        long wrongCategory = insertLedger(member.id(), traffic, "EXPENSE", 100, "2026-12-05", "Lunch Box", null);
        long wrongType = insertLedger(member.id(), salary, "INCOME", 100, "2026-12-05", "Lunch Box", null);
        long wrongMemo = insertLedger(member.id(), food, "EXPENSE", 100, "2026-12-05", "Dinner", null);
        long wrongTag = insertLedger(member.id(), food, "EXPENSE", 100, "2026-12-05", "Lunch Box", null);
        for (long id : new long[] {match, wrongDate, wrongCategory, wrongType, wrongMemo}) {
            insertLink(id, lunch, OLD_LINK_EPOCH);
        }
        assertThat(wrongTag).isNotEqualTo(match);

        ResultActions result = getLedgers(member, "from", "2026-12-01", "to", "2026-12-31", "type", "EXPENSE",
                "categoryId", String.valueOf(food), "tagId", String.valueOf(lunch), "keyword", "lunch");

        assertThat(itemIds(result)).containsExactly(match);
    }

    // ---- keyword (Q3)

    /** Q3 required: % and _ are searched as the characters themselves, not as wildcards. */
    @Test
    void keywordPercentAndUnderscoreAreLiteral() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-01", "할인 50% 적용", null);
        insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-01", "50원 할인", null);
        insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-01", "a_b", null);
        insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-01", "axb", null);

        assertThat(itemMemos(getLedgers(member, "keyword", "50%"))).containsExactly("할인 50% 적용");
        assertThat(itemMemos(getLedgers(member, "keyword", "a_b"))).containsExactly("a_b");
        assertThat(itemMemos(getLedgers(member, "keyword", "%"))).containsExactly("할인 50% 적용");
        assertThat(itemMemos(getLedgers(member, "keyword", "_"))).containsExactly("a_b");
    }

    /** R14: the escape character itself (! in the chosen scheme, and the backslash) is searched as text too. */
    @Test
    void keywordEscapeCharactersThemselvesAreLiteral() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        for (String memo : new String[] {"wow!", "wow", "a\\b", "ab", "x!!y", "x!y", "50!%", "50!", "50%"}) {
            insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-01", memo, null);
        }

        assertThat(itemMemos(getLedgers(member, "keyword", "wow!"))).containsExactly("wow!");
        assertThat(itemMemos(getLedgers(member, "keyword", "!")))
                .containsExactlyInAnyOrder("wow!", "x!!y", "x!y", "50!%", "50!");
        assertThat(itemMemos(getLedgers(member, "keyword", "!!"))).containsExactly("x!!y");
        assertThat(itemMemos(getLedgers(member, "keyword", "!%"))).containsExactly("50!%");
        assertThat(itemMemos(getLedgers(member, "keyword", "\\"))).containsExactly("a\\b");
        assertThat(itemMemos(getLedgers(member, "keyword", "a\\b"))).containsExactly("a\\b");
        assertThat(itemMemos(getLedgers(member, "keyword", "\\b"))).containsExactly("a\\b");
    }

    @Test
    void keywordIsAPartialCaseInsensitiveMatchWithTrimmedEnds() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-01", "Morning LATTE time", null);
        insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-01", "tea", null);
        insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-01", null, null);

        assertThat(itemMemos(getLedgers(member, "keyword", "latte"))).containsExactly("Morning LATTE time");
        assertThat(itemMemos(getLedgers(member, "keyword", "LaTtE"))).containsExactly("Morning LATTE time");
        assertThat(itemMemos(getLedgers(member, "keyword", "  latte  "))).containsExactly("Morning LATTE time");
        assertThat(itemMemos(getLedgers(member, "keyword", "ning la"))).containsExactly("Morning LATTE time");
    }

    /** Q3: only the memo is searched, not the payment method or the tag names. */
    @Test
    void keywordDoesNotSearchPaymentMethodOrTagNames() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long ledger = insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-01", "메모", "신용카드");
        insertLink(ledger, insertTag(member.id(), "점심"), OLD_LINK_EPOCH);

        assertThat(itemIds(getLedgers(member, "keyword", "신용"))).isEmpty();
        assertThat(itemIds(getLedgers(member, "keyword", "점심"))).isEmpty();
    }

    @Test
    void keywordSearchNeverReturnsAnotherMembersLedger() throws Exception {
        Member member = newMember();
        Member other = newMember();
        insertLedger(other.id(), idOf(other.id(), "EXPENSE", "식비"), "EXPENSE", 100, "2026-12-01", "공통 메모", null);
        long mine = insertLedger(member.id(), idOf(member.id(), "EXPENSE", "식비"), "EXPENSE", 100, "2026-12-01",
                "공통 메모", null);

        assertThat(itemIds(getLedgers(member, "keyword", "공통"))).containsExactly(mine);
    }

    private static String emptyPageJson() {
        return "{\"data\":{\"items\":[],\"page\":0,\"size\":20,\"totalElements\":0,\"totalPages\":0}}";
    }
}
