package com.cashnest.statistics;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;

/** STAT-04 category-expense-changes: 수용 기준 D1~D5, 월 범위, yearMonth 검증, 인증. */
class CategoryExpenseChangesApiTest extends CategoryStatisticsTestSupport {

    private static String itemJson(long id, String name, String color, String icon, long current, long previous,
                                   long diff, String changeRate) {
        return "{\"categoryId\":" + id + ",\"categoryName\":" + quote(name) + ",\"color\":" + quote(color)
                + ",\"icon\":" + quote(icon) + ",\"currentAmount\":" + current + ",\"previousAmount\":" + previous
                + ",\"diff\":" + diff + ",\"changeRate\":" + changeRate + "}";
    }

    private static String bodyJson(String yearMonth, String previous, String... items) {
        return "{\"data\":{\"yearMonth\":" + quote(yearMonth) + ",\"previousYearMonth\":" + quote(previous)
                + ",\"items\":[" + String.join(",", items) + "]}}";
    }

    // D1, D2, D3: 형태, 증가·감소·신규·소멸
    @Test
    void returnsStrictShapeWithDiffAndChangeRate() throws Exception {
        Member member = newMember();
        long food = expenseCategory(member, "식비");
        long bus = expenseCategory(member, "교통");
        long cafe = expenseCategory(member, "카페·간식");
        expenseIn(member, food, "2026-11-10", 10000);
        expenseIn(member, food, "2026-12-10", 12500);
        expenseIn(member, bus, "2026-11-30", 4000);
        expenseIn(member, cafe, "2026-12-01", 3000);

        // diff: 식비 +2500, 교통 -4000, 카페 +3000 -> |diff| 내림차순: 교통, 카페, 식비
        getCategoryExpenseChanges(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(bodyJson("2026-12", "2026-11",
                        itemJson(bus, "교통", "#3B82F6", "BUS", 0, 4000, -4000, "-100.0"),
                        itemJson(cafe, "카페·간식", "#EAB308", "COFFEE", 3000, 0, 3000, "null"),
                        itemJson(food, "식비", "#F97316", "UTENSILS", 12500, 10000, 2500, "25.0")),
                        JsonCompareMode.STRICT));
    }

    // D1: 연초는 전년 12월
    @Test
    void previousYearMonthOfJanuaryIsPreviousDecember() throws Exception {
        Member member = newMember();
        long food = expenseCategory(member, "식비");
        expenseIn(member, food, "2025-12-31", 100);
        expenseIn(member, food, "2026-01-01", 150);

        getCategoryExpenseChanges(member, "?yearMonth=2026-01")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.yearMonth").value("2026-01"))
                .andExpect(jsonPath("$.data.previousYearMonth").value("2025-12"))
                .andExpect(jsonPath("$.data.items[0].diff").value(50))
                .andExpect(jsonPath("$.data.items[0].changeRate").value(50.0));
    }

    // D3: HALF_UP 1자리, 음수
    @Test
    void changeRateIsRoundedHalfUpToOneDecimalAndCanBeNegative() throws Exception {
        Member member = newMember();
        long food = expenseCategory(member, "식비");
        long bus = expenseCategory(member, "교통");
        expenseIn(member, food, "2026-11-10", 3);
        expenseIn(member, food, "2026-12-10", 4);
        expenseIn(member, bus, "2026-11-10", 3);
        expenseIn(member, bus, "2026-12-10", 1);

        // 식비 +1/3 = 33.3, 교통 -2/3 = -66.7
        getCategoryExpenseChanges(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].categoryId").value(bus))
                .andExpect(jsonPath("$.data.items[0].changeRate").value(-66.7))
                .andExpect(jsonPath("$.data.items[1].categoryId").value(food))
                .andExpect(jsonPath("$.data.items[1].changeRate").value(33.3));
    }

    // D3: current 0이면 -100.0, previous 0이면 JSON null
    @Test
    void zeroCurrentIsMinusHundredAndZeroPreviousIsJsonNull() throws Exception {
        Member member = newMember();
        long food = expenseCategory(member, "식비");
        long bus = expenseCategory(member, "교통");
        expenseIn(member, food, "2026-11-10", 500);
        expenseIn(member, bus, "2026-12-10", 700);

        getCategoryExpenseChanges(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].categoryId").value(bus))
                .andExpect(jsonPath("$.data.items[0].changeRate").value((Object) null))
                .andExpect(jsonPath("$.data.items[0].changeRate").isEmpty())
                .andExpect(jsonPath("$.data.items[1].categoryId").value(food))
                .andExpect(jsonPath("$.data.items[1].changeRate").value(-100.0));
    }

    // D4: |diff| 같으면 categoryId 오름차순(양수·음수 혼합)
    @Test
    void equalAbsoluteDiffIsOrderedByCategoryIdAscending() throws Exception {
        Member member = newMember();
        long food = expenseCategory(member, "식비");
        long cafe = expenseCategory(member, "카페·간식");
        long bus = expenseCategory(member, "교통");
        expenseIn(member, food, "2026-11-10", 1000);   // -1000
        expenseIn(member, bus, "2026-12-10", 1000);    // +1000
        expenseIn(member, cafe, "2026-11-10", 100);
        expenseIn(member, cafe, "2026-12-10", 100);    // diff 0, 두 달 모두 금액 있음

        getCategoryExpenseChanges(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(3))
                .andExpect(jsonPath("$.data.items[0].categoryId").value(food))
                .andExpect(jsonPath("$.data.items[1].categoryId").value(bus))
                .andExpect(jsonPath("$.data.items[2].categoryId").value(cafe))
                .andExpect(jsonPath("$.data.items[2].diff").value(0))
                .andExpect(jsonPath("$.data.items[2].changeRate").value(0.0));
    }

    // D5: 하한 2000-01은 전월 1999-12(데이터 있어도 전월 금액은 집계 가능하나 여기선 없음)
    @Test
    void lowerBoundaryYearMonthHasPreviousYearMonth199912AndNullChangeRate() throws Exception {
        Member member = newMember();
        long food = expenseCategory(member, "식비");
        expenseIn(member, food, "2000-01-15", 300);

        getCategoryExpenseChanges(member, "?yearMonth=2000-01")
                .andExpect(status().isOk())
                .andExpect(content().json(bodyJson("2000-01", "1999-12",
                        itemJson(food, "식비", "#F97316", "UTENSILS", 300, 0, 300, "null")), JsonCompareMode.STRICT));
    }

    // 월 범위 경계: 전월 1일~이번 달 말일 포함, 그 밖과 INCOME 제외
    @Test
    void rangeIncludesBothMonthsFullyAndExcludesOutsideAndIncome() throws Exception {
        Member member = newMember();
        long food = expenseCategory(member, "식비");
        expenseIn(member, food, "2026-10-31", 1);        // 제외
        expenseIn(member, food, "2026-11-01", 10);       // 전월 첫날
        expenseIn(member, food, "2026-11-30", 100);      // 전월 말일
        expenseIn(member, food, "2026-12-01", 1000);     // 이번 달 첫날
        expenseIn(member, food, "2026-12-31", 10000);    // 이번 달 말일
        expenseIn(member, food, "2027-01-01", 100000);   // 제외
        income(member, "2026-12-05", 5000);              // 제외
        income(member, "2026-11-05", 5000);              // 제외

        getCategoryExpenseChanges(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(bodyJson("2026-12", "2026-11",
                        itemJson(food, "식비", "#F97316", "UTENSILS", 11000, 110, 10890, "9900.0")),
                        JsonCompareMode.STRICT));
    }

    // 두 달 모두 금액 없는 카테고리는 제외, 지출이 없으면 items []
    @Test
    void monthsWithoutExpensesReturnEmptyItems() throws Exception {
        Member member = newMember();
        expense(member, "2026-10-31", 5);
        income(member, "2026-12-01", 5);

        getCategoryExpenseChanges(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(bodyJson("2026-12", "2026-11"), JsonCompareMode.STRICT));
    }

    // 이름 변경 뒤 새 이름·같은 이름 카테고리는 항목도 따로·다른 회원 제외
    @Test
    void usesCurrentCategoryValuesSplitsSameNamesAndExcludesOtherMembers() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long first = newExpenseCategory(member, "간식", "#111111", "COFFEE");
        long second = newExpenseCategory(member, "간식", "#222222", "GIFT");
        long theirs = newExpenseCategory(other, "간식", "#333333", "GIFT");
        expenseIn(member, first, "2026-12-01", 300);
        expenseIn(member, second, "2026-11-01", 100);
        expenseIn(other, theirs, "2026-12-01", 99999);
        jdbc.update("UPDATE categories SET name = ? WHERE id = ?", "새이름", first);

        getCategoryExpenseChanges(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(bodyJson("2026-12", "2026-11",
                        itemJson(first, "새이름", "#111111", "COFFEE", 300, 0, 300, "null"),
                        itemJson(second, "간식", "#222222", "GIFT", 0, 100, -100, "-100.0")),
                        JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-13", "1999-12", "2100-01"})
    void invalidYearMonthReturnsInvalidInput(String yearMonth) throws Exception {
        Member member = newMember();

        getCategoryExpenseChanges(member, "?yearMonth=" + yearMonth)
                .andExpect(status().isBadRequest())
                .andExpect(content().json(yearMonthInvalidBody(), JsonCompareMode.STRICT));
    }

    @Test
    void upperBoundaryYearMonthIsAccepted() throws Exception {
        Member member = newMember();
        long food = expenseCategory(member, "식비");
        expenseIn(member, food, "2099-11-30", 100);
        expenseIn(member, food, "2099-12-31", 150);

        getCategoryExpenseChanges(member, "?yearMonth=2099-12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.previousYearMonth").value("2099-11"))
                .andExpect(jsonPath("$.data.items[0].diff").value(50));
    }

    // B2
    @Test
    void withoutLoginReturnsUnauthorized() throws Exception {
        getCategoryExpenseChanges(null, "?yearMonth=2026-12")
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }
}
