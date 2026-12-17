package com.cashnest.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.support.ApiTestSupport;
import com.cashnest.support.SetCookie;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MvcResult;

/** L1, L2, L3, L4 */
class LoginApiTest extends ApiTestSupport {

    private static String invalid(String field, String reason) {
        return "{\"code\":\"INVALID_INPUT\",\"message\":\"입력값을 확인해주세요.\",\"details\":[{\"field\":\""
                + field + "\",\"reason\":\"" + reason + "\"}]}";
    }

    @Test
    void loginReturnsNoContentWithTokenCookiesAndCsrfCookie() throws Exception {
        String email = uniqueEmail();
        signupAndGetId(email);

        MvcResult result = loginRequest(email, VALID_PASSWORD)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andReturn();

        List<SetCookie> cookies = SetCookie.all(result.getResponse());
        SetCookie access = SetCookie.find(result.getResponse(), "access_token").orElseThrow();
        SetCookie refresh = SetCookie.find(result.getResponse(), "refresh_token").orElseThrow();
        assertIssuedAuthCookie(access, 1740);
        assertIssuedAuthCookie(refresh, 1209600);
        assertThat(cookies.stream().map(SetCookie::name))
                .containsExactlyInAnyOrder("access_token", "refresh_token", "XSRF-TOKEN");
    }

    /** P1 (W1) */
    @Test
    void loginIssuesFreshCsrfCookieWithSameAttributesAsCsrfEndpoint() throws Exception {
        String email = uniqueEmail();
        signupAndGetId(email);

        MvcResult result = loginRequest(email, VALID_PASSWORD).andExpect(status().isNoContent()).andReturn();

        SetCookie csrf = SetCookie.find(result.getResponse(), "XSRF-TOKEN").orElseThrow();
        assertThat(csrf.value()).isNotEmpty();
        assertThat(csrf.has("HttpOnly")).isFalse();
        assertThat(csrf.has("Secure")).isTrue();
        assertThat(csrf.attribute("SameSite")).isEqualTo("Lax");
        assertThat(csrf.attribute("Path")).isEqualTo("/");
        assertThat(csrf.attribute("Max-Age")).isEqualTo("1209600");
        assertThat(csrf.has("Domain")).isFalse();
    }

    /** P2 (W1) */
    @Test
    void refreshWithCsrfTokenIssuedAtLoginIsNotForbidden() throws Exception {
        String email = uniqueEmail();
        signupAndGetId(email);
        MvcResult login = loginOk(email);
        String csrf = SetCookie.find(login.getResponse(), "XSRF-TOKEN")
                .orElseThrow(() -> new AssertionError("login did not issue XSRF-TOKEN")).value();

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(new Cookie("XSRF-TOKEN", csrf))
                        .header("X-XSRF-TOKEN", csrf)
                        .cookie(cookieOf(login, "refresh_token"), cookieOf(login, "access_token")))
                .andExpect(status().isNoContent());
    }

    /** P3 (W1), regression guard: currently also satisfied */
    @Test
    void failedLoginIssuesNoCsrfCookie() throws Exception {
        String email = uniqueEmail();
        signupAndGetId(email);

        MvcResult wrongPassword = loginRequest(email, "Wrong1234!@#$").andExpect(status().isUnauthorized()).andReturn();
        MvcResult blankEmail = loginRequest("", "admin").andExpect(status().isBadRequest()).andReturn();

        assertThat(SetCookie.find(wrongPassword.getResponse(), "XSRF-TOKEN")).isEmpty();
        assertThat(SetCookie.find(blankEmail.getResponse(), "XSRF-TOKEN")).isEmpty();
    }

    @Test
    void loginAcceptsEmailWithDifferentCaseAndSpaces() throws Exception {
        String email = uniqueEmail();
        signupAndGetId(email);

        loginRequest("  " + email.toUpperCase() + " ", VALID_PASSWORD).andExpect(status().isNoContent());
    }

    @Test
    void wrongPasswordReturnsUnauthorized() throws Exception {
        String email = uniqueEmail();
        signupAndGetId(email);

        loginRequest(email, "Wrong1234!@#$")
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(INVALID_CREDENTIALS_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void unknownEmailReturnsSameUnauthorizedResponse() throws Exception {
        loginRequest(uniqueEmail(), VALID_PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(INVALID_CREDENTIALS_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void failedLoginIssuesNoTokenCookies() throws Exception {
        MvcResult result = loginRequest(uniqueEmail(), VALID_PASSWORD).andExpect(status().isUnauthorized()).andReturn();

        assertThat(SetCookie.find(result.getResponse(), "access_token")).isEmpty();
        assertThat(SetCookie.find(result.getResponse(), "refresh_token")).isEmpty();
    }

    @Test
    void blankEmailReturnsBadRequest() throws Exception {
        loginRequest("", "admin")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalid("email", "이메일을 입력해주세요."), JsonCompareMode.STRICT));
    }

    @Test
    void blankPasswordReturnsBadRequest() throws Exception {
        loginRequest(uniqueEmail(), "")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalid("password", "비밀번호를 입력해주세요."), JsonCompareMode.STRICT));
    }

    @Test
    void emailLengthBoundaryIs254() throws Exception {
        // the format is not checked at login, so only the length matters
        String email254 = "a".repeat(254);
        String email255 = "a".repeat(255);

        loginRequest(email254, "admin").andExpect(status().isUnauthorized());
        loginRequest(email255, "admin")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalid("email", "이메일은 254자 이하로 입력해주세요."), JsonCompareMode.STRICT));
    }

    @Test
    void passwordLengthBoundaryIs64() throws Exception {
        loginRequest(uniqueEmail(), "a".repeat(64)).andExpect(status().isUnauthorized());
        loginRequest(uniqueEmail(), "a".repeat(65))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalid("password", "비밀번호는 64자 이하로 입력해주세요."), JsonCompareMode.STRICT));
    }

    @Test
    void malformedEmailIsNotRejectedAtLogin() throws Exception {
        loginRequest("not-an-email", "short").andExpect(status().isUnauthorized());
    }

    @Test
    void koreanPasswordOf64CharsOverBcryptByteLimitReturnsUnauthorizedNotServerError() throws Exception {
        String email = uniqueEmail();
        signupAndGetId(email);
        String korean64 = "가".repeat(64);
        assertThat(korean64.getBytes(java.nio.charset.StandardCharsets.UTF_8).length).isGreaterThan(72);

        loginRequest(email, korean64)
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(INVALID_CREDENTIALS_BODY, JsonCompareMode.STRICT));
        loginRequest(uniqueEmail(), korean64)
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(INVALID_CREDENTIALS_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void loginStoresHashedRefreshTokenWithFourteenDayExpiry() throws Exception {
        String email = uniqueEmail();
        long userId = signupAndGetId(email);

        Instant before = Instant.now();
        MvcResult result = loginOk(email);
        Instant after = Instant.now();

        String raw = SetCookie.find(result.getResponse(), "refresh_token").orElseThrow().value();
        assertThat(raw).matches("[A-Za-z0-9_-]{43}"); // 32 bytes, Base64URL, no padding
        List<Map<String, Object>> rows = refreshRows(userId);
        assertThat(rows).hasSize(1);
        String hash = (String) rows.get(0).get("token_hash");
        assertThat(hash).matches("[0-9a-f]{64}").isEqualTo(sha256Hex(raw)).isNotEqualTo(raw);
        assertThat(refreshExpiresAt(userId)).isBetween(
                before.plus(Duration.ofDays(14)).minusSeconds(5), after.plus(Duration.ofDays(14)).plusSeconds(5));
    }

    @Test
    void everyLoginWithoutCookieCreatesAnotherRow() throws Exception {
        String email = uniqueEmail();
        long userId = signupAndGetId(email);

        loginOk(email);
        loginOk(email);

        assertThat(refreshRows(userId)).hasSize(2);
    }

    @Test
    void loginWithRefreshCookieDeletesThatRowAndKeepsOtherDevices() throws Exception {
        String email = uniqueEmail();
        long userId = signupAndGetId(email);
        MvcResult deviceA = loginOk(email);
        MvcResult deviceB = loginOk(email);
        String hashA = sha256Hex(cookieOf(deviceA, "refresh_token").getValue());
        String hashB = sha256Hex(cookieOf(deviceB, "refresh_token").getValue());

        MvcResult deviceAAgain = loginOk(email, cookieOf(deviceA, "refresh_token"));

        String hashAAgain = sha256Hex(cookieOf(deviceAAgain, "refresh_token").getValue());
        assertThat(refreshRows(userId)).extracting(row -> row.get("token_hash"))
                .containsExactlyInAnyOrder(hashB, hashAAgain)
                .doesNotContain(hashA);
    }

    @Test
    void loginWithUnknownRefreshCookieStillSucceeds() throws Exception {
        String email = uniqueEmail();
        long userId = signupAndGetId(email);

        loginOk(email, new Cookie("refresh_token", "unknown-refresh-token-value"));

        assertThat(refreshRows(userId)).hasSize(1);
    }

    @Test
    void loginDeletesExpiredRowsOfSameUserOnly() throws Exception {
        String email = uniqueEmail();
        long userId = signupAndGetId(email);
        long otherUserId = signupAndGetId(uniqueEmail());
        String expiredOwn = "e".repeat(64);
        String expiredOther = "f".repeat(64);
        insertRefreshRow(userId, expiredOwn, "now() - interval '1 day'");
        insertRefreshRow(otherUserId, expiredOther, "now() - interval '1 day'");

        loginOk(email);

        assertThat(countRefreshByHash(expiredOwn)).isZero();
        assertThat(countRefreshByHash(expiredOther)).isEqualTo(1);
        assertThat(refreshRows(userId)).hasSize(1);
    }
}
