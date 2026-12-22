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
 * DS6 기본 달: yearMonth가 없으면 달은 {@code YearMonth.now(clock)}이다. clock을 2028-02-29T15:30:00Z로
 * 고정했고 이는 Asia/Seoul로 2028-03-01 00:30이므로, UTC 기준 기본값(2028-02)이면 실패한다.
 */
@Import(DailySummaryDefaultMonthApiTest.FixedClockConfig.class)
class DailySummaryDefaultMonthApiTest extends DailySummaryTestSupport {

    @TestConfiguration
    static class FixedClockConfig {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2028-02-29T15:30:00Z"), ZoneId.of("Asia/Seoul"));
        }
    }

    @Test
    void withoutYearMonthTheCurrentMonthInSeoulIsUsed() throws Exception {
        Member member = newMember();
        expense(member, "2028-02-29", 1);
        expense(member, "2028-03-01", 20);
        income(member, "2028-03-31", 300);

        getDailySummary(member, "")
                .andExpect(status().isOk())
                .andExpect(content().json(summaryJson("2028-03", 300, 20,
                        dailyItemJson("2028-03-01", 0, 20, 1),
                        dailyItemJson("2028-03-31", 300, 0, 1)), JsonCompareMode.STRICT));
    }
}
