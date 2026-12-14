package com.cashnest.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.support.ApiTestSupport;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MvcResult;

/** O1, O2, O3 */
class LogoutApiTest extends ApiTestSupport {

    @Test
    void logoutReturnsNoContentDeletesCookiesAndRemovesCurrentRow() throws Exception {
        String email = uniqueEmail();
        long userId = signupAndGetId(email);
        MvcResult login = loginOk(email);
        String hash = sha256Hex(cookieOf(login, "refresh_token").getValue());
        assertThat(countRefreshByHash(hash)).isEqualTo(1);

        MvcResult result = mockMvc.perform(csrfPost("/api/auth/logout")
                        .cookie(cookieOf(login, "refresh_token"), cookieOf(login, "access_token")))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andReturn();

        assertBothAuthCookiesDeleted(result);
        assertThat(countRefreshByHash(hash)).isZero();
        assertThat(refreshRows(userId)).isEmpty();
    }

    @Test
    void logoutKeepsOtherDeviceRows() throws Exception {
        String email = uniqueEmail();
        long userId = signupAndGetId(email);
        MvcResult deviceA = loginOk(email);
        MvcResult deviceB = loginOk(email);
        String hashB = sha256Hex(cookieOf(deviceB, "refresh_token").getValue());

        mockMvc.perform(csrfPost("/api/auth/logout").cookie(cookieOf(deviceA, "refresh_token")))
                .andExpect(status().isNoContent());

        assertThat(refreshRows(userId)).extracting(row -> row.get("token_hash")).containsExactly(hashB);
    }

    @Test
    void logoutWorksWithoutAnyCookie() throws Exception {
        MvcResult result = mockMvc.perform(csrfPost("/api/auth/logout"))
                .andExpect(status().isNoContent())
                .andReturn();

        assertBothAuthCookiesDeleted(result);
    }

    @Test
    void logoutWithUnknownRefreshTokenReturnsNoContent() throws Exception {
        MvcResult result = mockMvc.perform(csrfPost("/api/auth/logout")
                        .cookie(new Cookie("refresh_token", "unknown-refresh-token-value")))
                .andExpect(status().isNoContent())
                .andReturn();

        assertBothAuthCookiesDeleted(result);
    }

    @Test
    void logoutDoesNotRequireAValidAccessToken() throws Exception {
        String email = uniqueEmail();
        MvcResult login = signupAndLogin(email);

        MvcResult result = mockMvc.perform(csrfPost("/api/auth/logout")
                        .cookie(cookieOf(login, "refresh_token"), new Cookie("access_token", "expired.or.garbage")))
                .andExpect(status().isNoContent())
                .andReturn();

        assertBothAuthCookiesDeleted(result);
    }

    @Test
    void refreshWithLoggedOutTokenReturnsUnauthorized() throws Exception {
        String email = uniqueEmail();
        MvcResult login = signupAndLogin(email);
        Cookie refresh = cookieOf(login, "refresh_token");
        mockMvc.perform(csrfPost("/api/auth/refresh").cookie(refresh)).andExpect(status().isNoContent());

        mockMvc.perform(csrfPost("/api/auth/logout").cookie(refresh)).andExpect(status().isNoContent());

        mockMvc.perform(csrfPost("/api/auth/refresh").cookie(refresh))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(REFRESH_INVALID_BODY, JsonCompareMode.STRICT));
    }
}
