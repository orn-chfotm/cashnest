package com.cashnest.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.support.ApiTestSupport;
import com.cashnest.support.SetCookie;
import jakarta.servlet.http.Cookie;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * 인증된 요청이 XSRF-TOKEN 쿠키를 삭제해서는 안 된다. 이전 테스트는 요청마다 새 토큰을 붙여서
 * 쿠키가 삭제되는 것을 볼 수 없었으므로, 이 테스트들은 대신 브라우저와 같은 cookie jar를 유지한다.
 */
class CsrfCookieKeptApiTest extends ApiTestSupport {

    /** 최소한의 브라우저 쿠키 저장소: 응답의 Set-Cookie를 모두 적용하고 저장된 쿠키를 다시 보낸다. */
    private static final class CookieJar {
        private final Map<String, String> cookies = new LinkedHashMap<>();

        void apply(MvcResult result) {
            for (SetCookie cookie : SetCookie.all(result.getResponse())) {
                if (cookie.value().isEmpty() || "0".equals(cookie.attribute("Max-Age"))) {
                    cookies.remove(cookie.name());
                } else {
                    cookies.put(cookie.name(), cookie.value());
                }
            }
        }

        String get(String name) {
            return cookies.get(name);
        }

        MockHttpServletRequestBuilder send(MockHttpServletRequestBuilder request, boolean withCsrfHeader) {
            cookies.forEach((name, value) -> request.cookie(new Cookie(name, value)));
            if (withCsrfHeader && cookies.containsKey("XSRF-TOKEN")) {
                request.header("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
            }
            return request;
        }
    }

    private CookieJar loggedInJar() throws Exception {
        MvcResult login = signupAndLogin(uniqueEmail());
        CookieJar jar = new CookieJar();
        jar.apply(login);
        assertThat(jar.get("access_token")).isNotEmpty();
        assertThat(jar.get("refresh_token")).isNotEmpty();
        assertThat(jar.get("XSRF-TOKEN")).isNotEmpty();
        return jar;
    }

    private static void assertXsrfNotDeleted(MvcResult result) {
        SetCookie.all(result.getResponse()).stream()
                .filter(cookie -> cookie.name().equals("XSRF-TOKEN"))
                .forEach(cookie -> {
                    assertThat(cookie.value()).as("XSRF-TOKEN value in Set-Cookie").isNotEmpty();
                    assertThat(cookie.attribute("Max-Age")).as("XSRF-TOKEN Max-Age").isNotEqualTo("0");
                });
    }

    /** AC1 */
    @Test
    void authenticatedGetMeDoesNotDeleteXsrfCookie() throws Exception {
        CookieJar jar = loggedInJar();

        MvcResult me = mockMvc.perform(jar.send(get("/api/users/me"), false))
                .andExpect(status().isOk())
                .andReturn();

        assertXsrfNotDeleted(me);
    }

    /** AC2 */
    @Test
    void authenticatedRefreshDoesNotDeleteXsrfCookie() throws Exception {
        CookieJar jar = loggedInJar();

        MvcResult refresh = mockMvc.perform(jar.send(post("/api/auth/refresh"), true))
                .andExpect(status().isNoContent())
                .andReturn();

        assertXsrfNotDeleted(refresh);
    }

    /** AC3 */
    @Test
    void consecutiveMutatingRequestsWithBrowserCookieJarAreNeverForbidden() throws Exception {
        CookieJar jar = loggedInJar();
        String xsrfAfterLogin = jar.get("XSRF-TOKEN");

        for (int i = 0; i < 3; i++) {
            MvcResult me = mockMvc.perform(jar.send(get("/api/users/me"), false))
                    .andExpect(status().isOk())
                    .andReturn();
            jar.apply(me);

            MvcResult refresh = mockMvc.perform(jar.send(post("/api/auth/refresh"), true))
                    .andExpect(status().isNoContent())
                    .andReturn();
            jar.apply(refresh);

            assertThat(jar.get("XSRF-TOKEN")).as("XSRF-TOKEN kept in the jar (round " + i + ")")
                    .isEqualTo(xsrfAfterLogin);
        }

        MvcResult logout = mockMvc.perform(jar.send(post("/api/auth/logout"), true))
                .andExpect(status().isNoContent())
                .andReturn();
        assertBothAuthCookiesDeleted(logout);
    }

    /** 회귀: 로그아웃은 여전히 원래 삭제하던 인증 쿠키만 삭제하고, 인증되지 않은 POST는 403이다. */
    @Test
    void unauthenticatedPostWithoutCsrfStillForbidden() throws Exception {
        mockMvc.perform(post("/api/auth/logout")).andExpect(status().isForbidden());
    }
}
