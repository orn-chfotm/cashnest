package com.cashnest.ai;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.ai.domain.AiFeature;
import com.cashnest.ai.service.AiUsageTicket;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;

/** GET /api/ai/usages(API 계약 §7). 시각은 로그인 전에 정한다(access token도 같은 Clock을 쓴다). */
class AiUsageApiTest extends AiTestSupport {

    private record Member(long id, Cookie accessToken) {
    }

    private Member newMember() throws Exception {
        String email = uniqueEmail();
        long id = signupAndGetId(email);
        return new Member(id, cookieOf(loginOk(email), "access_token"));
    }

    private ResultActions getUsages(Member member) throws Exception {
        return mockMvc.perform(get("/api/ai/usages").cookie(member.accessToken()));
    }

    private static String item(String feature, String period, int limit, int used, int remaining, String resetAt) {
        return "{\"feature\":\"" + feature + "\",\"period\":\"" + period + "\",\"limit\":" + limit + ",\"used\":" + used
                + ",\"remaining\":" + remaining + ",\"resetAt\":\"" + resetAt + "\"}";
    }

    private void expectUsages(Member member, String... items) throws Exception {
        getUsages(member)
                .andExpect(status().isOk())
                .andExpect(content().json("{\"data\":{\"items\":[" + String.join(",", items) + "]}}",
                        JsonCompareMode.STRICT));
    }

    /** 2026-12-27(Asia/Seoul)의 세 항목. */
    private void expectToday(Member member, int scanUsed, int reportUsed, int chatUsed) throws Exception {
        expectUsages(member,
                item("UPLOAD_SCAN", "DAY", 20, scanUsed, 20 - scanUsed, "2026-12-27T15:00:00Z"),
                item("REPORT", "MONTH", 5, reportUsed, 5 - reportUsed, "2026-12-31T15:00:00Z"),
                item("CHAT", "DAY", 30, chatUsed, 30 - chatUsed, "2026-12-27T15:00:00Z"));
    }

    @Test
    void responseMatchesTheContractExample() throws Exception {
        Member member = newMember();
        insertUsage(member.id(), AiFeature.UPLOAD_SCAN, "2026-12-27", 3);

        expectToday(member, 3, 0, 0);
    }

    @Test
    void featuresWithoutARecordHaveZeroUsed() throws Exception {
        expectToday(newMember(), 0, 0, 0);
    }

    @Test
    void usedFollowsConsumeAndCancel() throws Exception {
        Member member = newMember();

        AiUsageTicket chat = aiUsageService.consume(member.id(), AiFeature.CHAT);
        aiUsageService.consume(member.id(), AiFeature.CHAT);
        aiUsageService.consume(member.id(), AiFeature.REPORT);
        expectToday(member, 0, 1, 2);

        aiUsageService.cancel(chat);
        expectToday(member, 0, 1, 1);
    }

    @Test
    void remainingIsZeroWhenUsedExceedsTheLimit() throws Exception {
        Member member = newMember();
        insertUsage(member.id(), AiFeature.CHAT, "2026-12-27", 33);

        expectUsages(member,
                item("UPLOAD_SCAN", "DAY", 20, 0, 20, "2026-12-27T15:00:00Z"),
                item("REPORT", "MONTH", 5, 0, 5, "2026-12-31T15:00:00Z"),
                item("CHAT", "DAY", 30, 33, 0, "2026-12-27T15:00:00Z"));
    }

    @Test
    void rowsOfPastPeriodsAndOtherMembersAreNotCounted() throws Exception {
        Member member = newMember();
        Member other = newMember();
        insertUsage(member.id(), AiFeature.UPLOAD_SCAN, "2026-12-26", 9);
        insertUsage(member.id(), AiFeature.REPORT, "2026-11-01", 4);
        insertUsage(member.id(), AiFeature.CHAT, "2026-12-26", 30);
        insertUsage(other.id(), AiFeature.UPLOAD_SCAN, "2026-12-27", 5);
        insertUsage(other.id(), AiFeature.REPORT, "2026-12-01", 2);

        expectToday(member, 0, 0, 0);
        expectToday(other, 5, 2, 0);
    }

    @Test
    void resetAtFollowsThePeriodBoundaryAtYearEnd() throws Exception {
        at("2026-12-31T23:59:59+09:00");
        Member member = newMember();
        insertUsage(member.id(), AiFeature.CHAT, "2026-12-31", 2);
        insertUsage(member.id(), AiFeature.REPORT, "2026-12-01", 3);

        expectUsages(member,
                item("UPLOAD_SCAN", "DAY", 20, 0, 20, "2026-12-31T15:00:00Z"),
                item("REPORT", "MONTH", 5, 3, 2, "2026-12-31T15:00:00Z"),
                item("CHAT", "DAY", 30, 2, 28, "2026-12-31T15:00:00Z"));

        at("2027-01-01T00:00:00+09:00");

        expectUsages(member,
                item("UPLOAD_SCAN", "DAY", 20, 0, 20, "2027-01-01T15:00:00Z"),
                item("REPORT", "MONTH", 5, 0, 5, "2027-01-31T15:00:00Z"),
                item("CHAT", "DAY", 30, 0, 30, "2027-01-01T15:00:00Z"));
    }

    @Test
    void anonymousRequestIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/ai/usages"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }
}
