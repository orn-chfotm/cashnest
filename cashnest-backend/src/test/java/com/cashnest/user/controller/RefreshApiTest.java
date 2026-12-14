package com.cashnest.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.support.ApiTestSupport;
import com.cashnest.support.SetCookie;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MvcResult;

/** R3 (R1 and R2 are in UsersMeApiTest) */
class RefreshApiTest extends ApiTestSupport {

    @Test
    void validRefreshTokenIssuesOnlyNewAccessTokenCookie() throws Exception {
        String email = uniqueEmail();
        MvcResult login = signupAndLogin(email);

        MvcResult result = mockMvc.perform(csrfPost("/api/auth/refresh").cookie(cookieOf(login, "refresh_token")))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andReturn();

        SetCookie access = SetCookie.find(result.getResponse(), "access_token").orElseThrow();
        assertIssuedAuthCookie(access, 1740);
        assertThat(SetCookie.find(result.getResponse(), "refresh_token")).isEmpty();
    }

    @Test
    void refreshDoesNotRotateOrExtendTheStoredToken() throws Exception {
        String email = uniqueEmail();
        long userId = signupAndGetId(email);
        MvcResult login = loginOk(email);
        Instant expiresAtBefore = refreshExpiresAt(userId);
        String hash = sha256Hex(cookieOf(login, "refresh_token").getValue());

        mockMvc.perform(csrfPost("/api/auth/refresh").cookie(cookieOf(login, "refresh_token")))
                .andExpect(status().isNoContent());

        assertThat(refreshRows(userId)).hasSize(1);
        assertThat(countRefreshByHash(hash)).isEqualTo(1);
        assertThat(refreshExpiresAt(userId)).isEqualTo(expiresAtBefore);
    }

    @Test
    void newAccessTokenAuthenticatesRequests() throws Exception {
        String email = uniqueEmail();
        MvcResult login = signupAndLogin(email);
        MvcResult refreshed = mockMvc.perform(csrfPost("/api/auth/refresh").cookie(cookieOf(login, "refresh_token")))
                .andExpect(status().isNoContent())
                .andReturn();

        mockMvc.perform(get("/api/users/me").cookie(cookieOf(refreshed, "access_token")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(email));
    }

    @Test
    void missingRefreshCookieReturnsUnauthorizedAndDeletesBothCookies() throws Exception {
        MvcResult result = mockMvc.perform(csrfPost("/api/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(REFRESH_INVALID_BODY, JsonCompareMode.STRICT))
                .andReturn();

        assertBothAuthCookiesDeleted(result);
    }

    @Test
    void unknownRefreshTokenReturnsUnauthorizedAndDeletesBothCookies() throws Exception {
        MvcResult result = mockMvc.perform(csrfPost("/api/auth/refresh")
                        .cookie(new Cookie("refresh_token", "unknown-refresh-token-value")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(REFRESH_INVALID_BODY, JsonCompareMode.STRICT))
                .andReturn();

        assertBothAuthCookiesDeleted(result);
    }

    @Test
    void expiredRefreshTokenReturnsUnauthorizedAndDeletesBothCookies() throws Exception {
        long userId = signupAndGetId(uniqueEmail());
        String raw = "expired-refresh-token-raw-value-" + userId;
        insertRefreshRow(userId, sha256Hex(raw), "now() - interval '1 second'");

        MvcResult result = mockMvc.perform(csrfPost("/api/auth/refresh").cookie(new Cookie("refresh_token", raw)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(REFRESH_INVALID_BODY, JsonCompareMode.STRICT))
                .andReturn();

        assertBothAuthCookiesDeleted(result);
    }

    @Test
    void notYetExpiredRowStoredBySha256IsAccepted() throws Exception {
        long userId = signupAndGetId(uniqueEmail());
        String raw = "valid-refresh-token-raw-value-" + userId;
        insertRefreshRow(userId, sha256Hex(raw), "now() + interval '1 day'");

        mockMvc.perform(csrfPost("/api/auth/refresh").cookie(new Cookie("refresh_token", raw)))
                .andExpect(status().isNoContent());
    }

    @Test
    void storedHashValueUsedAsCookieIsRejected() throws Exception {
        long userId = signupAndGetId(uniqueEmail());
        String raw = "another-raw-token-value-" + userId;
        String hash = sha256Hex(raw);
        insertRefreshRow(userId, hash, "now() + interval '1 day'");

        mockMvc.perform(csrfPost("/api/auth/refresh").cookie(new Cookie("refresh_token", hash)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(REFRESH_INVALID_BODY, JsonCompareMode.STRICT));
    }
}
