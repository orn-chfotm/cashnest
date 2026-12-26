package com.cashnest.statistics;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;

/** GET /api/statistics/monthly-trend 수용 기준(R1~R4, yearMonth 검증, 401). */
class MonthlyTrendApiTest extends MonthlyStatisticsTestSupport {

    // R1: 연도 경계, 오래된 달부터, 빈 달 0, 기준 월 포함
    @Test
    void sixMonthsAcrossYearBoundaryAreOrderedOldestFirstWithEmptyMonthsZero() throws Exception {
        Member member = newMember();
        income(member, "2025-09-01", 1000);
        expense(member, "2025-09-30", 100);
        expense(member, "2025-12-31", 40);
        income(member, "2026-01-01", 50);
        expense(member, "2026-02-28", 7);
        expense(member, "2025-08-31", 99999);
        expense(member, "2026-03-01", 99999);

        getMonthlyTrend(member, "?yearMonth=2026-02&months=6")
                .andExpect(status().isOk())
                .andExpect(content().json(trendJson(
                        trendItemJson("2025-09", 1000, 100),
                        trendItemJson("2025-10", 0, 0),
                        trendItemJson("2025-11", 0, 0),
                        trendItemJson("2025-12", 0, 40),
                        trendItemJson("2026-01", 50, 0),
                        trendItemJson("2026-02", 0, 7)), JsonCompareMode.STRICT));
    }

    // R1: months 생략 시 6
    @Test
    void monthsDefaultsToSix() throws Exception {
        Member member = newMember();

        getMonthlyTrend(member, "?yearMonth=2026-12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(6))
                .andExpect(jsonPath("$.data.items[0].yearMonth").value("2026-07"))
                .andExpect(jsonPath("$.data.items[5].yearMonth").value("2026-12"));
    }

    // R1: 12개월
    @Test
    void twelveMonthsReturnsTwelveItems() throws Exception {
        Member member = newMember();
        expense(member, "2026-01-10", 3);

        getMonthlyTrend(member, "?yearMonth=2026-12&months=12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(12))
                .andExpect(jsonPath("$.data.items[0].yearMonth").value("2026-01"))
                .andExpect(jsonPath("$.data.items[0].expense").value(3))
                .andExpect(jsonPath("$.data.items[11].yearMonth").value("2026-12"));
    }

    // R1: 다른 회원 제외
    @Test
    void otherMembersTransactionsAreExcluded() throws Exception {
        Member member = newMember();
        Member other = newMember();
        expense(member, "2026-12-10", 100);
        expense(other, "2026-12-10", 9000);
        income(other, "2026-11-10", 9000);

        getMonthlyTrend(member, "?yearMonth=2026-12&months=6")
                .andExpect(jsonPath("$.data.items[5].expense").value(100))
                .andExpect(jsonPath("$.data.items[4].income").value(0));
    }

    // R2: 6 미만
    @Test
    void monthsBelowSixReturnsInvalidInput() throws Exception {
        Member member = newMember();

        getMonthlyTrend(member, "?yearMonth=2026-12&months=5")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("months", "조회 기간은 6개월 이상이어야 합니다."),
                        JsonCompareMode.STRICT));
    }

    // R2: 12 초과
    @Test
    void monthsAboveTwelveReturnsInvalidInput() throws Exception {
        Member member = newMember();

        getMonthlyTrend(member, "?yearMonth=2026-12&months=13")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("months", "조회 기간은 12개월 이하여야 합니다."),
                        JsonCompareMode.STRICT));
    }

    // R2: 숫자가 아님
    @Test
    void nonNumericMonthsReturnsInvalidInput() throws Exception {
        Member member = newMember();

        getMonthlyTrend(member, "?yearMonth=2026-12&months=abc")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("months", "형식이 올바르지 않습니다."),
                        JsonCompareMode.STRICT));
    }

    // R2: 6과 12는 허용
    @ParameterizedTest
    @ValueSource(ints = {6, 12})
    void boundaryMonthsAreAccepted(int months) throws Exception {
        Member member = newMember();

        getMonthlyTrend(member, "?yearMonth=2026-12&months=" + months)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(months));
    }

    // R3: 각 달의 값이 monthly-summary와 같다
    @Test
    void eachMonthMatchesMonthlySummary() throws Exception {
        Member member = newMember();
        income(member, "2026-10-05", 800);
        expense(member, "2026-10-31", 130);
        expense(member, "2026-11-01", 55);
        income(member, "2026-12-31", 12);

        getMonthlySummary(member, "?yearMonth=2026-10")
                .andExpect(jsonPath("$.data.income").value(800))
                .andExpect(jsonPath("$.data.expense").value(130));
        getMonthlySummary(member, "?yearMonth=2026-11")
                .andExpect(jsonPath("$.data.income").value(0))
                .andExpect(jsonPath("$.data.expense").value(55));
        getMonthlySummary(member, "?yearMonth=2026-12")
                .andExpect(jsonPath("$.data.income").value(12))
                .andExpect(jsonPath("$.data.expense").value(0));
        getMonthlyTrend(member, "?yearMonth=2026-12&months=6")
                .andExpect(jsonPath("$.data.items[3].yearMonth").value("2026-10"))
                .andExpect(jsonPath("$.data.items[3].income").value(800))
                .andExpect(jsonPath("$.data.items[3].expense").value(130))
                .andExpect(jsonPath("$.data.items[4].yearMonth").value("2026-11"))
                .andExpect(jsonPath("$.data.items[4].income").value(0))
                .andExpect(jsonPath("$.data.items[4].expense").value(55))
                .andExpect(jsonPath("$.data.items[5].yearMonth").value("2026-12"))
                .andExpect(jsonPath("$.data.items[5].income").value(12))
                .andExpect(jsonPath("$.data.items[5].expense").value(0));
    }

    // R4: 1999년 달은 0이고 400이 아니라 200
    @Test
    void rangeBefore2000IsFilledWithZeros() throws Exception {
        Member member = newMember();
        expense(member, "1999-12-31", 5);
        income(member, "2000-01-01", 70);
        expense(member, "2000-03-31", 9);

        getMonthlyTrend(member, "?yearMonth=2000-03&months=6")
                .andExpect(status().isOk())
                .andExpect(content().json(trendJson(
                        trendItemJson("1999-10", 0, 0),
                        trendItemJson("1999-11", 0, 0),
                        trendItemJson("1999-12", 0, 5),
                        trendItemJson("2000-01", 70, 0),
                        trendItemJson("2000-02", 0, 0),
                        trendItemJson("2000-03", 0, 9)), JsonCompareMode.STRICT));
    }

    // R4: 2000-01 기준 12개월은 1999-02부터
    @Test
    void twelveMonthsFrom200001StartsAt199902() throws Exception {
        Member member = newMember();

        getMonthlyTrend(member, "?yearMonth=2000-01&months=12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(12))
                .andExpect(jsonPath("$.data.items[0].yearMonth").value("1999-02"))
                .andExpect(jsonPath("$.data.items[11].yearMonth").value("2000-01"));
    }

    // yearMonth 오류
    @ParameterizedTest
    @ValueSource(strings = {"2026-13", "1999-12", "2100-01", "abc"})
    void invalidYearMonthReturnsInvalidInput(String yearMonth) throws Exception {
        Member member = newMember();

        getMonthlyTrend(member, "?yearMonth=" + yearMonth + "&months=6")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(yearMonthInvalidBody(), JsonCompareMode.STRICT));
    }

    // yearMonth 경계 허용
    @ParameterizedTest
    @ValueSource(strings = {"2000-01", "2099-12"})
    void boundaryYearMonthsAreAccepted(String yearMonth) throws Exception {
        Member member = newMember();

        getMonthlyTrend(member, "?yearMonth=" + yearMonth)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(6))
                .andExpect(jsonPath("$.data.items[5].yearMonth").value(yearMonth));
    }

    // B2: 로그인하지 않으면 401
    @Test
    void withoutLoginReturnsUnauthorized() throws Exception {
        getMonthlyTrend(null, "?yearMonth=2026-12")
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }
}
