package com.cashnest.global.error.handler;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** P4 (W6): Spring Security exceptions thrown in a controller are not turned into 500 by GlobalExceptionHandler. */
@Import(SecurityExceptionRethrowTest.ThrowingController.class)
class SecurityExceptionRethrowTest extends ApiTestSupport {

    @RestController
    static class ThrowingController {

        @GetMapping("/api/test-support/access-denied")
        String accessDenied() {
            throw new AccessDeniedException("denied");
        }

        @GetMapping("/api/test-support/unauthenticated")
        String unauthenticated() {
            throw new InsufficientAuthenticationException("not authenticated");
        }
    }

    @Test
    void accessDeniedFromControllerReturnsForbidden() throws Exception {
        var login = signupAndLogin(uniqueEmail());

        mockMvc.perform(get("/api/test-support/access-denied").cookie(cookieOf(login, "access_token")))
                .andExpect(status().isForbidden())
                .andExpect(content().json(FORBIDDEN_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void authenticationExceptionFromControllerReturnsUnauthorized() throws Exception {
        var login = signupAndLogin(uniqueEmail());

        mockMvc.perform(get("/api/test-support/unauthenticated").cookie(cookieOf(login, "access_token")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }
}
