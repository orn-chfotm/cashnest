package com.cashnest.statistics;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.util.List;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** monthly-summary·monthly-trend API 테스트의 공용 도우미. */
public abstract class MonthlyStatisticsTestSupport extends DailySummaryTestSupport {

    /** GET /api/statistics/monthly-summary{query}를 호출한다. */
    protected ResultActions getMonthlySummary(Member member, String query) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/statistics/monthly-summary" + query);
        if (member != null) {
            request.cookie(member.accessToken());
        }
        return mockMvc.perform(request);
    }

    /** GET /api/statistics/monthly-trend{query}를 호출한다. */
    protected ResultActions getMonthlyTrend(Member member, String query) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/statistics/monthly-trend" + query);
        if (member != null) {
            request.cookie(member.accessToken());
        }
        return mockMvc.perform(request);
    }

    protected static String monthlySummaryJson(String yearMonth, long income, long expense, long balance) {
        return "{\"data\":{\"yearMonth\":" + quote(yearMonth) + ",\"income\":" + income + ",\"expense\":" + expense
                + ",\"balance\":" + balance + "}}";
    }

    protected static String trendJson(String... items) {
        return "{\"data\":{\"items\":[" + String.join(",", List.of(items)) + "]}}";
    }

    protected static String trendItemJson(String yearMonth, long income, long expense) {
        return "{\"yearMonth\":" + quote(yearMonth) + ",\"income\":" + income + ",\"expense\":" + expense + "}";
    }
}
