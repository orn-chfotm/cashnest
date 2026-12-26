package com.cashnest.statistics;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;

/** STAT-02 category-expenses: 수용 기준 C1~C4, 월 범위, yearMonth 검증, 인증. */
class CategoryExpensesApiTest extends CategoryStatisticsTestSupport {

    private static String itemJson(long id, String name, String color, String icon, long amount, String ratio) {
        return "{\"categoryId\":" + id + ",\"categoryName\":" + quote(name) + ",\"color\":" + quote(color)
                + ",\"icon\":" + quote(icon) + ",\"amount\":" + amount + ",\"ratio\":" + ratio + "}";
    }

    private static String bodyJson(String yearMonth, long total, String... items) {
        return "{\"data\":{\"yearMonth\":" + quote(yearMonth) + ",\"totalExpense\":" + total
                + ",\"items\":[" + String.join(",", items) + "]}}";
    }

    // C1, C2: 형태, 카테고리 현재 값, 정렬, totalExpense 일치
    @Test
    void returnsStrictShapeSortedByAmountDescendingThenCategoryId() throws Exception {
        Member member = newMember();
        long food = expenseCategory(member, "식비");
        long cafe = expenseCategory(member, "카페·간식");
        long bus = expenseCategory(member, "교통");
        expenseIn(member, food, "2026-12-01", 3000);
        expenseIn(member, food, "2026-12-20", 1000);
        expenseIn(member, cafe, "2026-12-02", 2000);
        expenseIn(member, bus, "2026-12-03", 2000);
        expenseIn(member, bus, "2026-12-04", 2000);

        // 교통 4000, 식비 4000(같은 금액이면 categoryId 오름차순: 식비 < 교통), 카페 2000
        getCategoryExpenses(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(bodyJson("2026-12", 10000,
                        itemJson(food, "식비", "#F97316", "UTENSILS", 4000, "40.0"),
                        itemJson(bus, "교통", "#3B82F6", "BUS", 4000, "40.0"),
                        itemJson(cafe, "카페·간식", "#EAB308", "COFFEE", 2000, "20.0")), JsonCompareMode.STRICT));
    }

    // C2: totalExpense는 같은 데이터의 daily-summary 월 expense와 같다
    @Test
    void totalExpenseEqualsDailySummaryExpense() throws Exception {
        Member member = newMember();
        expense(member, "2026-12-01", 7000);
        expense(member, "2026-12-31", 500);
        income(member, "2026-12-10", 99999);

        getDailySummary(member, "?yearMonth=2026-12")
                .andExpect(jsonPath("$.data.expense").value(7500));
        getCategoryExpenses(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(7500));
    }

    // C1: 이름 변경 뒤에는 새 이름
    @Test
    void renamedCategoryShowsCurrentNameColorAndIcon() throws Exception {
        Member member = newMember();
        long food = expenseCategory(member, "식비");
        expenseIn(member, food, "2026-12-01", 1000);
        jdbc.update("UPDATE categories SET name = ?, color = ?, icon = ? WHERE id = ?",
                "외식", "#000000", "PIZZA", food);

        getCategoryExpenses(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(bodyJson("2026-12", 1000,
                        itemJson(food, "외식", "#000000", "PIZZA", 1000, "100.0")), JsonCompareMode.STRICT));
    }

    // C3: HALF_UP 1자리
    @Test
    void ratioIsRoundedHalfUpToOneDecimal() throws Exception {
        Member member = newMember();
        long a = expenseCategory(member, "식비");
        long b = expenseCategory(member, "교통");
        expenseIn(member, a, "2026-12-01", 1);
        expenseIn(member, b, "2026-12-01", 2);

        getCategoryExpenses(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].categoryId").value(b))
                .andExpect(jsonPath("$.data.items[0].ratio").value(66.7))
                .andExpect(jsonPath("$.data.items[1].ratio").value(33.3));
    }

    @Test
    void ratioOneSixthRoundsUpTo16Point7AndSumNeedNotBeHundred() throws Exception {
        Member member = newMember();
        long a = expenseCategory(member, "식비");
        long b = expenseCategory(member, "교통");
        long c = expenseCategory(member, "쇼핑");
        long d = expenseCategory(member, "교육");
        long e = expenseCategory(member, "기타");
        expenseIn(member, a, "2026-12-01", 1);
        expenseIn(member, b, "2026-12-01", 1);
        expenseIn(member, c, "2026-12-01", 1);
        expenseIn(member, d, "2026-12-01", 1);
        expenseIn(member, e, "2026-12-01", 1);
        expenseIn(member, expenseCategory(member, "저축"), "2026-12-01", 1);

        // 6개 모두 1/6 = 16.666... -> 16.7, 합 100.2
        getCategoryExpenses(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(6))
                .andExpect(jsonPath("$.data.items.length()").value(6))
                .andExpect(jsonPath("$.data.items[0].ratio").value(16.7))
                .andExpect(jsonPath("$.data.items[5].ratio").value(16.7));
    }

    // C3: 지출이 없으면 items []
    @Test
    void monthWithoutExpensesReturnsZeroAndEmptyItems() throws Exception {
        Member member = newMember();
        income(member, "2026-12-10", 5000);
        expense(member, "2026-11-30", 100);

        getCategoryExpenses(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(bodyJson("2026-12", 0), JsonCompareMode.STRICT));
    }

    // C4: 이름이 같은 카테고리는 따로
    @Test
    void sameNamedCategoriesAreSeparateItems() throws Exception {
        Member member = newMember();
        long first = newExpenseCategory(member, "간식", "#111111", "COFFEE");
        long second = newExpenseCategory(member, "간식", "#222222", "GIFT");
        expenseIn(member, first, "2026-12-01", 300);
        expenseIn(member, second, "2026-12-02", 100);

        getCategoryExpenses(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(bodyJson("2026-12", 400,
                        itemJson(first, "간식", "#111111", "COFFEE", 300, "75.0"),
                        itemJson(second, "간식", "#222222", "GIFT", 100, "25.0")), JsonCompareMode.STRICT));
    }

    // C4: 다른 회원 거래·카테고리 제외
    @Test
    void otherMembersLedgersAndCategoriesAreExcluded() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long mine = expenseCategory(member, "식비");
        long theirs = expenseCategory(other, "식비");
        expenseIn(member, mine, "2026-12-10", 100);
        expenseIn(other, theirs, "2026-12-10", 9999);

        getCategoryExpenses(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(bodyJson("2026-12", 100,
                        itemJson(mine, "식비", "#F97316", "UTENSILS", 100, "100.0")), JsonCompareMode.STRICT));
    }

    // 월 범위 양 끝 포함, 인접 달·INCOME 제외
    @Test
    void monthRangeIncludesBothEndsAndExcludesNeighboursAndIncome() throws Exception {
        Member member = newMember();
        long food = expenseCategory(member, "식비");
        expenseIn(member, food, "2026-11-30", 1);
        expenseIn(member, food, "2026-12-01", 10);
        expenseIn(member, food, "2026-12-31", 100);
        expenseIn(member, food, "2027-01-01", 1000);
        income(member, "2026-12-15", 5000);

        getCategoryExpenses(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(bodyJson("2026-12", 110,
                        itemJson(food, "식비", "#F97316", "UTENSILS", 110, "100.0")), JsonCompareMode.STRICT));
    }

    // 월 큰 금액은 int 범위를 넘는다
    @Test
    void amountsAboveIntRangeAreSummedAsLong() throws Exception {
        Member member = newMember();
        long food = expenseCategory(member, "식비");
        expenseIn(member, food, "2026-12-01", 2_000_000_000L);
        expenseIn(member, food, "2026-12-02", 2_000_000_000L);

        getCategoryExpenses(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(4_000_000_000L))
                .andExpect(jsonPath("$.data.items[0].amount").value(4_000_000_000L));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-13", "1999-12", "2100-01"})
    void invalidYearMonthReturnsInvalidInput(String yearMonth) throws Exception {
        Member member = newMember();

        getCategoryExpenses(member, "?yearMonth=" + yearMonth)
                .andExpect(status().isBadRequest())
                .andExpect(content().json(yearMonthInvalidBody(), JsonCompareMode.STRICT));
    }

    @Test
    void boundaryYearMonthsAreAccepted() throws Exception {
        Member member = newMember();
        long food = expenseCategory(member, "식비");
        expenseIn(member, food, "2000-01-31", 10);
        expenseIn(member, food, "2099-12-01", 20);

        getCategoryExpenses(member, "?yearMonth=2000-01")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(10));
        getCategoryExpenses(member, "?yearMonth=2099-12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(20));
    }

    // B2
    @Test
    void withoutLoginReturnsUnauthorized() throws Exception {
        getCategoryExpenses(null, "?yearMonth=2026-12")
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }
}
