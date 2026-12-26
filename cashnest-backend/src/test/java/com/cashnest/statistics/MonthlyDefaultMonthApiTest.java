package com.cashnest.statistics;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.json.JsonCompareMode;

/**
 * S4 기본 달: yearMonth가 없으면 달은 {@code YearMonth.now(clock)}이다. clock을 2028-02-29T15:30:00Z로
 * 고정했고 이는 Asia/Seoul로 2028-03-01 00:30이므로, UTC 기준 기본값(2028-02)이면 실패한다.
 * monthly-trend의 기준 월 기본값도 함께 확인한다.
 */
@Import(MonthlyDefaultMonthApiTest.FixedClockConfig.class)
class MonthlyDefaultMonthApiTest extends MonthlyStatisticsTestSupport {

    @TestConfiguration
    static class FixedClockConfig {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2028-02-29T15:30:00Z"), ZoneId.of("Asia/Seoul"));
        }
    }

    // S4
    @Test
    void monthlySummaryWithoutYearMonthUsesCurrentMonthInSeoul() throws Exception {
        Member member = newMember();
        expense(member, "2028-02-29", 1);
        expense(member, "2028-03-01", 20);
        income(member, "2028-03-31", 300);

        getMonthlySummary(member, "")
                .andExpect(status().isOk())
                .andExpect(content().json(monthlySummaryJson("2028-03", 300, 20, 280), JsonCompareMode.STRICT));
    }

    // R1: yearMonth 생략 시 이번 달이 마지막 항목, months 생략 시 6
    @Test
    void monthlyTrendWithoutParametersUsesCurrentMonthAndSixMonths() throws Exception {
        Member member = newMember();
        expense(member, "2027-09-15", 5);
        expense(member, "2027-10-15", 7);
        income(member, "2028-03-31", 300);
        expense(member, "2028-03-01", 20);
        expense(member, "2028-04-01", 9999);

        getMonthlyTrend(member, "")
                .andExpect(status().isOk())
                .andExpect(content().json(trendJson(
                        trendItemJson("2027-10", 0, 7),
                        trendItemJson("2027-11", 0, 0),
                        trendItemJson("2027-12", 0, 0),
                        trendItemJson("2028-01", 0, 0),
                        trendItemJson("2028-02", 0, 0),
                        trendItemJson("2028-03", 300, 20)), JsonCompareMode.STRICT));
    }
}
