package com.cashnest.statistics;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;

/** GET /api/statistics/monthly-summary 수용 기준(S1~S3, yearMonth 검증, 401). */
class MonthlySummaryApiTest extends MonthlyStatisticsTestSupport {

    // S1: 거래가 없으면 0·0·0
    @Test
    void noTransactionsReturnsZeros() throws Exception {
        Member member = newMember();

        getMonthlySummary(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(monthlySummaryJson("2026-12", 0, 0, 0), JsonCompareMode.STRICT));
    }

    // S1: 수입 - 지출 = balance
    @Test
    void balanceIsIncomeMinusExpense() throws Exception {
        Member member = newMember();
        income(member, "2026-12-01", 3000);
        income(member, "2026-12-15", 500);
        expense(member, "2026-12-02", 1200);
        expense(member, "2026-12-31", 300);

        getMonthlySummary(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(monthlySummaryJson("2026-12", 3500, 1500, 2000), JsonCompareMode.STRICT));
    }

    // S1: 지출이 더 크면 balance는 음수
    @Test
    void balanceCanBeNegative() throws Exception {
        Member member = newMember();
        income(member, "2026-12-01", 1000);
        expense(member, "2026-12-02", 4000);

        getMonthlySummary(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(content().json(monthlySummaryJson("2026-12", 1000, 4000, -3000), JsonCompareMode.STRICT));
    }

    // S2: 1일과 말일 포함, 전월 말일·다음 달 1일 제외
    @Test
    void monthRangeIncludesFirstAndLastDayOnly() throws Exception {
        Member member = newMember();
        expense(member, "2026-11-30", 1);
        expense(member, "2026-12-01", 10);
        expense(member, "2026-12-31", 100);
        expense(member, "2027-01-01", 1000);
        income(member, "2026-11-30", 2);
        income(member, "2026-12-01", 20);
        income(member, "2026-12-31", 200);
        income(member, "2027-01-01", 2000);

        getMonthlySummary(member, "?yearMonth=2026-12")
                .andExpect(content().json(monthlySummaryJson("2026-12", 220, 110, 110), JsonCompareMode.STRICT));
    }

    // S2: 2월 말일
    @Test
    void februaryEndsOn28InCommonYear() throws Exception {
        Member member = newMember();
        expense(member, "2027-01-31", 1);
        expense(member, "2027-02-01", 10);
        expense(member, "2027-02-28", 100);
        expense(member, "2027-03-01", 1000);

        getMonthlySummary(member, "?yearMonth=2027-02")
                .andExpect(content().json(monthlySummaryJson("2027-02", 0, 110, -110), JsonCompareMode.STRICT));
    }

    // S2: 윤년 2028-02-29
    @Test
    void februaryEndsOn29InLeapYear() throws Exception {
        Member member = newMember();
        expense(member, "2028-01-31", 1);
        expense(member, "2028-02-01", 10);
        expense(member, "2028-02-29", 100);
        expense(member, "2028-03-01", 1000);

        getMonthlySummary(member, "?yearMonth=2028-02")
                .andExpect(content().json(monthlySummaryJson("2028-02", 0, 110, -110), JsonCompareMode.STRICT));
    }

    // S2: 다른 회원의 거래는 제외
    @Test
    void otherMembersTransactionsAreExcluded() throws Exception {
        Member member = newMember();
        Member other = newMember();
        expense(member, "2026-12-10", 100);
        income(member, "2026-12-10", 400);
        expense(other, "2026-12-10", 9000);
        income(other, "2026-12-10", 70000);

        getMonthlySummary(member, "?yearMonth=2026-12")
                .andExpect(content().json(monthlySummaryJson("2026-12", 400, 100, 300), JsonCompareMode.STRICT));
    }

    // S3: daily-summary와 같은 데이터에서 income·expense가 일치
    @Test
    void incomeAndExpenseMatchDailySummary() throws Exception {
        Member member = newMember();
        income(member, "2026-12-01", 3000);
        income(member, "2026-12-20", 777);
        expense(member, "2026-12-01", 1200);
        expense(member, "2026-12-31", 345);
        expense(member, "2026-11-30", 99999);

        getDailySummary(member, "?yearMonth=2026-12")
                .andExpect(jsonPath("$.data.income").value(3777))
                .andExpect(jsonPath("$.data.expense").value(1545));
        getMonthlySummary(member, "?yearMonth=2026-12")
                .andExpect(jsonPath("$.data.income").value(3777))
                .andExpect(jsonPath("$.data.expense").value(1545))
                .andExpect(jsonPath("$.data.balance").value(2232));
    }

    // yearMonth 오류
    @ParameterizedTest
    @ValueSource(strings = {"2026-13", "1999-12", "2100-01", "abc", "2026-1"})
    void invalidYearMonthReturnsInvalidInput(String yearMonth) throws Exception {
        Member member = newMember();

        getMonthlySummary(member, "?yearMonth=" + yearMonth)
                .andExpect(status().isBadRequest())
                .andExpect(content().json(yearMonthInvalidBody(), JsonCompareMode.STRICT));
    }

    // yearMonth 경계 허용
    @Test
    void lowerBoundaryYearMonth200001IsAccepted() throws Exception {
        Member member = newMember();
        expense(member, "1999-12-31", 1);
        expense(member, "2000-01-01", 10);
        expense(member, "2000-01-31", 100);
        expense(member, "2000-02-01", 1000);

        getMonthlySummary(member, "?yearMonth=2000-01")
                .andExpect(status().isOk())
                .andExpect(content().json(monthlySummaryJson("2000-01", 0, 110, -110), JsonCompareMode.STRICT));
    }

    @Test
    void upperBoundaryYearMonth209912IsAccepted() throws Exception {
        Member member = newMember();
        expense(member, "2099-11-30", 1);
        expense(member, "2099-12-01", 10);
        expense(member, "2099-12-31", 100);

        getMonthlySummary(member, "?yearMonth=2099-12")
                .andExpect(status().isOk())
                .andExpect(content().json(monthlySummaryJson("2099-12", 0, 110, -110), JsonCompareMode.STRICT));
    }

    // B2: 로그인하지 않으면 401
    @Test
    void withoutLoginReturnsUnauthorized() throws Exception {
        getMonthlySummary(null, "?yearMonth=2026-12")
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }
}
