package com.cashnest.statistics;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.cashnest.ledger.LedgerApiTestSupport;
import java.util.List;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** daily-summary API 테스트의 공용 도우미. 테스트마다 자기 사용자를 만든다. */
public abstract class DailySummaryTestSupport extends LedgerApiTestSupport {

    /** GET /api/statistics/daily-summary{query}를 호출한다({@code query}는 "" 또는 "?yearMonth=..."). */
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

    /** 기본 카테고리 식비의 EXPENSE 거래를 넣는다. */
    protected void expense(Member member, String date, long amount) {
        insertLedger(member.id(), expenseCategory(member, "식비"), "EXPENSE", amount, date, null, null);
    }

    /** 기본 카테고리 월급의 INCOME 거래를 넣는다. */
    protected void income(Member member, String date, long amount) {
        insertLedger(member.id(), incomeCategory(member, "월급"), "INCOME", amount, date, null, null);
    }

    // ---- 기대 JSON(값 그대로)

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
