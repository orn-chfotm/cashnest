package com.cashnest.statistics;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.cashnest.ledger.LedgerApiTestSupport;
import java.util.List;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Shared helpers of the daily-summary API tests. Every test creates its own member. */
public abstract class DailySummaryTestSupport extends LedgerApiTestSupport {

    /** Calls GET /api/statistics/daily-summary{query} ({@code query} is "" or "?yearMonth=..."). */
    protected ResultActions getDailySummary(Member member, String query) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/statistics/daily-summary" + query);
        if (member != null) {
            request.cookie(member.accessToken());
        }
        return mockMvc.perform(request);
    }

    protected long expenseCategory(Member member, String name) {
        return idOf(member.id(), "EXPENSE", name);
    }

    protected long incomeCategory(Member member, String name) {
        return idOf(member.id(), "INCOME", name);
    }

    /** Inserts an EXPENSE ledger of the default category 식비. */
    protected void expense(Member member, String date, long amount) {
        insertLedger(member.id(), expenseCategory(member, "식비"), "EXPENSE", amount, date, null, null);
    }

    /** Inserts an INCOME ledger of the default category 월급. */
    protected void income(Member member, String date, long amount) {
        insertLedger(member.id(), incomeCategory(member, "월급"), "INCOME", amount, date, null, null);
    }

    // ---- expected JSON (literal values)

    protected static String summaryJson(String yearMonth, long income, long expense, String... items) {
        return "{\"data\":{\"yearMonth\":" + quote(yearMonth) + ",\"income\":" + income + ",\"expense\":" + expense
                + ",\"items\":[" + String.join(",", List.of(items)) + "]}}";
    }

    protected static String dailyItemJson(String date, long income, long expense, long count) {
        return "{\"date\":" + quote(date) + ",\"income\":" + income + ",\"expense\":" + expense
                + ",\"count\":" + count + "}";
    }

    protected static String yearMonthInvalidBody() {
        return invalidInputBody("yearMonth", "형식이 올바르지 않습니다.");
    }
}
