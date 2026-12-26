package com.cashnest.statistics;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

/**
 * yearMonth가 없으면 Clock 기준 이번 달이다. clock은 2028-02-29T15:30:00Z(Asia/Seoul로 2028-03-01)로 고정한다.
 * 두 API 모두 확인한다.
 */
@Import(CategoryStatisticsDefaultMonthApiTest.FixedClockConfig.class)
class CategoryStatisticsDefaultMonthApiTest extends CategoryStatisticsTestSupport {

    @TestConfiguration
    static class FixedClockConfig {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2028-02-29T15:30:00Z"), ZoneId.of("Asia/Seoul"));
        }
    }

    @Test
    void categoryExpensesUsesCurrentMonthInSeoul() throws Exception {
        Member member = newMember();
        expense(member, "2028-02-29", 1);
        expense(member, "2028-03-01", 20);

        getCategoryExpenses(member, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.yearMonth").value("2028-03"))
                .andExpect(jsonPath("$.data.totalExpense").value(20));
    }

    @Test
    void categoryExpenseChangesUsesCurrentMonthInSeoul() throws Exception {
        Member member = newMember();
        expense(member, "2028-02-29", 1);
        expense(member, "2028-03-01", 20);

        getCategoryExpenseChanges(member, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.yearMonth").value("2028-03"))
                .andExpect(jsonPath("$.data.previousYearMonth").value("2028-02"))
                .andExpect(jsonPath("$.data.items[0].currentAmount").value(20))
                .andExpect(jsonPath("$.data.items[0].previousAmount").value(1));
    }
}
