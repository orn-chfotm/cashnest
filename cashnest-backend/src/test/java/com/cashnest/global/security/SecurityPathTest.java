package com.cashnest.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MvcResult;

/** Security path rule (PM Q5-A): /api/auth/**, Swagger, /error are open; everything else needs authentication. */
class SecurityPathTest extends ApiTestSupport {

    private static final String NOT_FOUND_BODY = """
            {"code":"NOT_FOUND","message":"요청한 경로를 찾을 수 없습니다.","details":[]}""";

    @Test
    void unknownApiPathWithoutLoginReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/__not-found"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void unknownApiPathWithLoginReturnsNotFound() throws Exception {
        MvcResult login = signupAndLogin(uniqueEmail());

        mockMvc.perform(get("/api/__not-found").cookie(cookieOf(login, "access_token")))
                .andExpect(status().isNotFound())
                .andExpect(content().json(NOT_FOUND_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void unknownAuthPathIsOpenAndReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/auth/__not-found"))
                .andExpect(status().isNotFound())
                .andExpect(content().json(NOT_FOUND_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void apiDocsAreOpen() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    void swaggerUiIsOpen() throws Exception {
        int statusCode = mockMvc.perform(get("/swagger-ui/index.html")).andReturn().getResponse().getStatus();

        assertThat(statusCode).isEqualTo(200);
    }

    @Test
    void errorPathIsOpen() throws Exception {
        int statusCode = mockMvc.perform(get("/error")).andReturn().getResponse().getStatus();

        assertThat(statusCode).isNotIn(401, 403);
    }
}
