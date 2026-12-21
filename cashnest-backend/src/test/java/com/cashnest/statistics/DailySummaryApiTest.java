package com.cashnest.statistics;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;

/** DS1 to DS7 (ledger plan 2.14) and the daily-summary required tests (2.12). */
class DailySummaryApiTest extends DailySummaryTestSupport {

    // DS1, DS3: literal response shape and per-day amounts
    @Test
    void returnsStrictShapeWithDailyIncomeExpenseAndCount() throws Exception {
        Member member = newMember();
        expense(member, "2026-12-01", 12000);
        expense(member, "2026-12-01", 3000);
        income(member, "2026-12-01", 50000);
        expense(member, "2026-12-15", 700);

        getDailySummary(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(summaryJson("2026-12", 50000, 15700,
                        dailyItemJson("2026-12-01", 50000, 15000, 3),
                        dailyItemJson("2026-12-15", 0, 700, 1)), JsonCompareMode.STRICT));
    }

    // DS2: both ends of the month are included, the neighbours are not
    @Test
    void monthRangeIncludesFirstAndLastDayAndExcludesNeighbours() throws Exception {
        Member member = newMember();
        expense(member, "2026-11-30", 1);
        expense(member, "2026-12-01", 10);
        income(member, "2026-12-31", 100);
        expense(member, "2027-01-01", 1000);

        getDailySummary(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(summaryJson("2026-12", 100, 10,
                        dailyItemJson("2026-12-01", 0, 10, 1),
                        dailyItemJson("2026-12-31", 100, 0, 1)), JsonCompareMode.STRICT));
    }

    @Test
    void februaryOfCommonYearEndsOnThe28th() throws Exception {
        Member member = newMember();
        expense(member, "2026-01-31", 1);
        expense(member, "2026-02-01", 10);
        expense(member, "2026-02-28", 100);
        expense(member, "2026-03-01", 1000);

        getDailySummary(member, "?yearMonth=2026-02")
                .andExpect(status().isOk())
                .andExpect(content().json(summaryJson("2026-02", 0, 110,
                        dailyItemJson("2026-02-01", 0, 10, 1),
                        dailyItemJson("2026-02-28", 0, 100, 1)), JsonCompareMode.STRICT));
    }

    @Test
    void februaryOfLeapYear2028IncludesThe29th() throws Exception {
        Member member = newMember();
        expense(member, "2028-02-28", 10);
        expense(member, "2028-02-29", 100);
        expense(member, "2028-03-01", 1000);

        getDailySummary(member, "?yearMonth=2028-02")
                .andExpect(status().isOk())
                .andExpect(content().json(summaryJson("2028-02", 0, 110,
                        dailyItemJson("2028-02-28", 0, 10, 1),
                        dailyItemJson("2028-02-29", 0, 100, 1)), JsonCompareMode.STRICT));
    }

    // DS3: days without a ledger are absent, DS4: a month without ledgers is 0, 0 and []
    @Test
    void daysWithoutLedgersAreNotInItems() throws Exception {
        Member member = newMember();
        expense(member, "2026-12-03", 5);
        expense(member, "2026-12-20", 7);

        getDailySummary(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(summaryJson("2026-12", 0, 12,
                        dailyItemJson("2026-12-03", 0, 5, 1),
                        dailyItemJson("2026-12-20", 0, 7, 1)), JsonCompareMode.STRICT));
    }

    @Test
    void monthWithoutLedgersReturnsZerosAndEmptyItems() throws Exception {
        Member member = newMember();
        expense(member, "2026-11-30", 5);

        getDailySummary(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(summaryJson("2026-12", 0, 0), JsonCompareMode.STRICT));
    }

    // DS3: date ascending whatever the insertion order, count is income plus expense ledgers
    @Test
    void itemsAreOrderedByDateAscendingWithCount() throws Exception {
        Member member = newMember();
        expense(member, "2026-12-20", 7);
        income(member, "2026-12-02", 100);
        expense(member, "2026-12-10", 3);
        expense(member, "2026-12-10", 4);
        income(member, "2026-12-10", 20);
        expense(member, "2026-12-02", 1);

        getDailySummary(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(summaryJson("2026-12", 120, 15,
                        dailyItemJson("2026-12-02", 100, 1, 2),
                        dailyItemJson("2026-12-10", 20, 7, 3),
                        dailyItemJson("2026-12-20", 0, 7, 1)), JsonCompareMode.STRICT));
    }

    // DS4: month totals are the sum of the daily values, whatever the category, and exceed the int range
    @Test
    void monthTotalsAreTheSumOfDailyValuesRegardlessOfCategory() throws Exception {
        Member member = newMember();
        insertLedger(member.id(), expenseCategory(member, "식비"), "EXPENSE", 2_000_000_000L, "2026-12-05", null, null);
        insertLedger(member.id(), expenseCategory(member, "교통"), "EXPENSE", 2_000_000_000L, "2026-12-05", null, null);
        insertLedger(member.id(), expenseCategory(member, "저축"), "EXPENSE", 300, "2026-12-09", null, null);
        insertLedger(member.id(), incomeCategory(member, "월급"), "INCOME", 3_000_000_000L, "2026-12-09", null, null);
        insertLedger(member.id(), incomeCategory(member, "용돈"), "INCOME", 3_000_000_000L, "2026-12-25", null, null);

        getDailySummary(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(summaryJson("2026-12", 6_000_000_000L, 4_000_000_300L,
                        dailyItemJson("2026-12-05", 0, 4_000_000_000L, 2),
                        dailyItemJson("2026-12-09", 3_000_000_000L, 300, 2),
                        dailyItemJson("2026-12-25", 3_000_000_000L, 0, 1)), JsonCompareMode.STRICT));
    }

    // DS5: another member's ledgers on the same dates are not counted
    @Test
    void otherMembersLedgersAreExcludedEvenOnTheSameDate() throws Exception {
        Member member = newMember();
        Member other = newMember();
        expense(member, "2026-12-10", 100);
        income(member, "2026-12-10", 1000);
        expense(other, "2026-12-10", 9_999);
        income(other, "2026-12-10", 99_999);
        expense(other, "2026-12-11", 8);

        getDailySummary(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(summaryJson("2026-12", 1000, 100,
                        dailyItemJson("2026-12-10", 1000, 100, 2)), JsonCompareMode.STRICT));
        getDailySummary(other, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(summaryJson("2026-12", 99_999, 10_007,
                        dailyItemJson("2026-12-10", 99_999, 9_999, 2),
                        dailyItemJson("2026-12-11", 0, 8, 1)), JsonCompareMode.STRICT));
    }

    // DS6: format errors
    @ParameterizedTest
    @ValueSource(strings = {"2026-13", "2026-1", "abc", "2026-00", "202612", "2026-12-01"})
    void malformedYearMonthReturnsInvalidInputOnYearMonth(String yearMonth) throws Exception {
        Member member = newMember();

        getDailySummary(member, "?yearMonth=" + yearMonth)
                .andExpect(status().isBadRequest())
                .andExpect(content().json(yearMonthInvalidBody(), JsonCompareMode.STRICT));
    }

    // DS6: out of range (PL decision: same response as a format error)
    @ParameterizedTest
    @ValueSource(strings = {"1999-12", "2100-01"})
    void yearMonthOutOfRangeReturnsInvalidInputOnYearMonth(String yearMonth) throws Exception {
        Member member = newMember();

        getDailySummary(member, "?yearMonth=" + yearMonth)
                .andExpect(status().isBadRequest())
                .andExpect(content().json(yearMonthInvalidBody(), JsonCompareMode.STRICT));
    }

    // DS6: boundaries 2000-01 and 2099-12 are accepted, including their first and last day
    @Test
    void lowerBoundaryYearMonth200001IsAccepted() throws Exception {
        Member member = newMember();
        expense(member, "1999-12-31", 1);
        expense(member, "2000-01-01", 10);
        expense(member, "2000-01-31", 100);
        expense(member, "2000-02-01", 1000);

        getDailySummary(member, "?yearMonth=2000-01")
                .andExpect(status().isOk())
                .andExpect(content().json(summaryJson("2000-01", 0, 110,
                        dailyItemJson("2000-01-01", 0, 10, 1),
                        dailyItemJson("2000-01-31", 0, 100, 1)), JsonCompareMode.STRICT));
    }

    @Test
    void upperBoundaryYearMonth209912IsAccepted() throws Exception {
        Member member = newMember();
        expense(member, "2099-11-30", 1);
        expense(member, "2099-12-01", 10);
        expense(member, "2099-12-31", 100);

        getDailySummary(member, "?yearMonth=2099-12")
                .andExpect(status().isOk())
                .andExpect(content().json(summaryJson("2099-12", 0, 110,
                        dailyItemJson("2099-12-01", 0, 10, 1),
                        dailyItemJson("2099-12-31", 0, 100, 1)), JsonCompareMode.STRICT));
    }

    // DS6: queries that are not defined (type, categoryId, ...) are ignored
    @Test
    void undefinedQueriesAreIgnored() throws Exception {
        Member member = newMember();
        expense(member, "2026-12-10", 100);
        income(member, "2026-12-10", 1000);

        getDailySummary(member, "?yearMonth=2026-12&type=INCOME&categoryId=1&keyword=x&from=2026-12-11")
                .andExpect(status().isOk())
                .andExpect(content().json(summaryJson("2026-12", 1000, 100,
                        dailyItemJson("2026-12-10", 1000, 100, 2)), JsonCompareMode.STRICT));
    }

    // DS6: 401 without a login
    @Test
    void withoutLoginReturnsUnauthorized() throws Exception {
        getDailySummary(null, "?yearMonth=2026-12")
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }
}
