package com.cashnest.statistics;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 카테고리별 통계 API 테스트의 공용 도우미. DailySummaryTestSupport의 헬퍼를 그대로 쓴다. */
public abstract class CategoryStatisticsTestSupport extends DailySummaryTestSupport {

    protected ResultActions getCategoryExpenses(Member member, String query) throws Exception {
        return perform("/api/statistics/category-expenses" + query, member);
    }

    protected ResultActions getCategoryExpenseChanges(Member member, String query) throws Exception {
        return perform("/api/statistics/category-expense-changes" + query, member);
    }

    private ResultActions perform(String url, Member member) throws Exception {
        MockHttpServletRequestBuilder request = get(url);
        if (member != null) {
            request.cookie(member.accessToken());
        }
        return mockMvc.perform(request);
    }

    /** 지정한 EXPENSE 카테고리의 거래를 넣는다. */
    protected void expenseIn(Member member, long categoryId, String date, long amount) {
        insertLedger(member.id(), categoryId, "EXPENSE", amount, date, null, null);
    }

    /** 사용자에게 EXPENSE 카테고리를 추가하고 id를 돌려준다. */
    protected long newExpenseCategory(Member member, String name, String color, String icon) {
        return insertRow(member.id(), "EXPENSE", name, color, icon, 100 + (int) (Math.random() * 100000));
    }
}
