package com.cashnest.user.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.support.ApiTestSupport;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MvcResult;

/** R1, R2 */
class UsersMeApiTest extends ApiTestSupport {

    // 테스트용으로 build.gradle.kts가 설정한 가짜 키
    private static final SecretKey TEST_KEY =
            Keys.hmacShaKeyFor(System.getProperty("JWT_SECRET").getBytes(StandardCharsets.UTF_8));
    private static final SecretKey OTHER_KEY =
            Keys.hmacShaKeyFor("another-test-only-key-0123456789-abcdef".getBytes(StandardCharsets.UTF_8));

    private static String token(long userId, SecretKey key, Instant issuedAt, Duration lifetime) {
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(issuedAt.plus(lifetime)))
                .signWith(key)
                .compact();
    }

    @Test
    void validAccessTokenCookieReturnsIdAndEmail() throws Exception {
        String email = uniqueEmail();
        long userId = signupAndGetId(email);
        MvcResult login = loginOk(email);

        mockMvc.perform(get("/api/users/me").cookie(cookieOf(login, "access_token")))
                .andExpect(status().isOk())
                .andExpect(content().json(
                        "{\"data\":{\"id\":" + userId + ",\"email\":\"" + email + "\"}}", JsonCompareMode.STRICT));
    }

    @Test
    void tokenSignedWithTheServerKeyIsAccepted() throws Exception {
        String email = uniqueEmail();
        long userId = signupAndGetId(email);
        String token = token(userId, TEST_KEY, Instant.now(), Duration.ofMinutes(5));

        mockMvc.perform(get("/api/users/me").cookie(new Cookie("access_token", token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(email));
    }

    @Test
    void missingCookieReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void tamperedSignatureReturnsUnauthorized() throws Exception {
        String email = uniqueEmail();
        long userId = signupAndGetId(email);
        String token = token(userId, TEST_KEY, Instant.now(), Duration.ofMinutes(5));
        mockMvc.perform(get("/api/users/me").cookie(new Cookie("access_token", token))).andExpect(status().isOk());
        // 서명의 마지막 문자에는 해독할 때 버려지는 비트가 있어 바꿔도 같은 바이트일 수 있다. 첫 문자를 바꾼다
        int signatureStart = token.lastIndexOf('.') + 1;
        char first = token.charAt(signatureStart);
        String tampered = token.substring(0, signatureStart) + (first == 'A' ? 'B' : 'A')
                + token.substring(signatureStart + 1);

        mockMvc.perform(get("/api/users/me").cookie(new Cookie("access_token", tampered)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void tokenSignedWithAnotherKeyReturnsUnauthorized() throws Exception {
        String email = uniqueEmail();
        long userId = signupAndGetId(email);
        mockMvc.perform(get("/api/users/me")
                        .cookie(new Cookie("access_token", token(userId, TEST_KEY, Instant.now(), Duration.ofMinutes(5)))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/me")
                        .cookie(new Cookie("access_token", token(userId, OTHER_KEY, Instant.now(), Duration.ofMinutes(5)))))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void expiredTokenReturnsUnauthorized() throws Exception {
        String email = uniqueEmail();
        long userId = signupAndGetId(email);
        mockMvc.perform(get("/api/users/me")
                        .cookie(new Cookie("access_token", token(userId, TEST_KEY, Instant.now(), Duration.ofMinutes(5)))))
                .andExpect(status().isOk());
        String expired = token(userId, TEST_KEY, Instant.now().minus(Duration.ofHours(1)), Duration.ofMinutes(30));

        mockMvc.perform(get("/api/users/me").cookie(new Cookie("access_token", expired)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void unsignedTokenReturnsUnauthorized() throws Exception {
        String email = uniqueEmail();
        long userId = signupAndGetId(email);
        mockMvc.perform(get("/api/users/me")
                        .cookie(new Cookie("access_token", token(userId, TEST_KEY, Instant.now(), Duration.ofMinutes(5)))))
                .andExpect(status().isOk());
        String unsigned = Jwts.builder()
                .subject(String.valueOf(userId))
                .expiration(Date.from(Instant.now().plus(Duration.ofMinutes(5))))
                .compact();

        mockMvc.perform(get("/api/users/me").cookie(new Cookie("access_token", unsigned)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void garbageTokenReturnsUnauthorizedWithoutServerError() throws Exception {
        mockMvc.perform(get("/api/users/me").cookie(new Cookie("access_token", "not-a-jwt")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void authorizationHeaderIsNotUsed() throws Exception {
        String email = uniqueEmail();
        long userId = signupAndGetId(email);
        String token = token(userId, TEST_KEY, Instant.now(), Duration.ofMinutes(5));
        mockMvc.perform(get("/api/users/me").cookie(new Cookie("access_token", token))).andExpect(status().isOk());

        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void refreshTokenCookieAloneDoesNotAuthenticate() throws Exception {
        MvcResult login = signupAndLogin(uniqueEmail());

        mockMvc.perform(get("/api/users/me").cookie(cookieOf(login, "refresh_token")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }
}
