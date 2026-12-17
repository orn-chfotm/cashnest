package com.cashnest.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.support.ApiTestSupport;
import com.cashnest.support.SetCookie;
import jakarta.servlet.http.Cookie;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** C1, C2, C3 */
class CsrfApiTest extends ApiTestSupport {

    @Test
    void csrfEndpointIssuesReadableCookie() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andReturn();

        Optional<SetCookie> cookie = SetCookie.find(result.getResponse(), "XSRF-TOKEN");
        assertThat(cookie).isPresent();
        assertThat(cookie.get().value()).isNotEmpty();
        assertThat(cookie.get().has("HttpOnly")).isFalse();
        assertThat(cookie.get().has("Secure")).isTrue();
        assertThat(cookie.get().attribute("SameSite")).isEqualTo("Lax");
        assertThat(cookie.get().attribute("Max-Age")).isEqualTo("1209600");
        assertThat(cookie.get().attribute("Path")).isEqualTo("/");
    }

    @Test
    void tokenIssuedByCsrfEndpointIsAcceptedOnPost() throws Exception {
        MvcResult csrf = mockMvc.perform(get("/api/auth/csrf")).andExpect(status().isNoContent()).andReturn();
        String token = SetCookie.find(csrf.getResponse(), "XSRF-TOKEN").orElseThrow().value();

        mockMvc.perform(post("/api/auth/login")
                        .cookie(new Cookie("XSRF-TOKEN", token))
                        .header("X-XSRF-TOKEN", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(uniqueEmail(), VALID_PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(INVALID_CREDENTIALS_BODY, JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/auth/signup", "/api/auth/login", "/api/auth/refresh", "/api/auth/logout"})
    void postWithoutCsrfCookieAndHeaderIsForbidden(String path) throws Exception {
        assertForbidden(post(path));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/auth/signup", "/api/auth/login", "/api/auth/refresh", "/api/auth/logout"})
    void postWithCookieButWithoutHeaderIsForbidden(String path) throws Exception {
        assertForbidden(post(path).cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/auth/signup", "/api/auth/login", "/api/auth/refresh", "/api/auth/logout"})
    void postWithHeaderButWithoutCookieIsForbidden(String path) throws Exception {
        assertForbidden(post(path).header("X-XSRF-TOKEN", CSRF_TOKEN));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/auth/signup", "/api/auth/login", "/api/auth/refresh", "/api/auth/logout"})
    void postWithDifferentHeaderValueIsForbidden(String path) throws Exception {
        assertForbidden(post(path)
                .cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN))
                .header("X-XSRF-TOKEN", "another-token-value"));
    }

    private void assertForbidden(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(uniqueEmail(), VALID_PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(content().json(FORBIDDEN_BODY, JsonCompareMode.STRICT));
    }
}
