package com.cashnest.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Base for API tests: security filter chain applied (BE test doc rule 1), real PostgreSQL (Testcontainers),
 * no profile. Every test uses its own unique e-mail, so tests do not depend on table cleanup.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
public abstract class ApiTestSupport {

    protected static final String CSRF_TOKEN = "test-csrf-token-value";
    protected static final String VALID_PASSWORD = "Abcd1234!@#$";

    protected static final String FORBIDDEN_BODY = """
            {"code":"FORBIDDEN","message":"접근 권한이 없습니다.","details":[]}""";
    protected static final String UNAUTHORIZED_BODY = """
            {"code":"UNAUTHORIZED","message":"로그인이 필요합니다.","details":[]}""";
    protected static final String INVALID_CREDENTIALS_BODY = """
            {"code":"AUTH_INVALID_CREDENTIALS","message":"이메일 또는 비밀번호가 올바르지 않습니다.","details":[]}""";
    protected static final String REFRESH_INVALID_BODY = """
            {"code":"AUTH_REFRESH_INVALID","message":"로그인이 만료되었습니다. 다시 로그인해주세요.","details":[]}""";
    protected static final String EMAIL_DUPLICATED_BODY = """
            {"code":"USER_EMAIL_DUPLICATED","message":"이미 가입된 이메일입니다.","details":[]}""";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    protected JdbcTemplate jdbc;

    protected MockMvc mockMvc;

    @BeforeEach
    void setUpMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    protected static String uniqueEmail() {
        return "user-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "@example.com";
    }

    protected static String quote(String value) {
        if (value == null) {
            return "null";
        }
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    protected static String credentials(String email, String password) {
        return "{\"email\":" + quote(email) + ",\"password\":" + quote(password) + "}";
    }

    /** POST carrying a matching XSRF-TOKEN cookie and X-XSRF-TOKEN header. */
    protected static MockHttpServletRequestBuilder csrfPost(String path) {
        return post(path)
                .cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN))
                .header("X-XSRF-TOKEN", CSRF_TOKEN);
    }

    protected ResultActions signup(String email, String password) throws Exception {
        return mockMvc.perform(csrfPost("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(credentials(email, password)));
    }

    protected long signupAndGetId(String email) throws Exception {
        MvcResult result = signup(email, VALID_PASSWORD).andExpect(status().isCreated()).andReturn();
        Number id = JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.data.id");
        return id.longValue();
    }

    protected ResultActions loginRequest(String email, String password, Cookie... cookies) throws Exception {
        MockHttpServletRequestBuilder request = csrfPost("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(credentials(email, password));
        if (cookies.length > 0) {
            request.cookie(cookies);
        }
        return mockMvc.perform(request);
    }

    protected MvcResult loginOk(String email, Cookie... cookies) throws Exception {
        return loginRequest(email, VALID_PASSWORD, cookies).andExpect(status().isNoContent()).andReturn();
    }

    /** Signs up a new user and logs in. Returns the login result. */
    protected MvcResult signupAndLogin(String email) throws Exception {
        signupAndGetId(email);
        return loginOk(email);
    }

    protected static Cookie cookieOf(MvcResult result, String name) {
        SetCookie cookie = SetCookie.find(result.getResponse(), name)
                .orElseThrow(() -> new AssertionError("no Set-Cookie named " + name));
        return new Cookie(name, cookie.value());
    }

    protected long userIdOf(String email) {
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    protected List<Map<String, Object>> refreshRows(long userId) {
        return jdbc.queryForList("SELECT token_hash FROM refresh_tokens WHERE user_id = ?", userId);
    }

    /** expires_at of the only refresh_tokens row of the user. */
    protected Instant refreshExpiresAt(long userId) {
        return jdbc.queryForObject("SELECT expires_at FROM refresh_tokens WHERE user_id = ?",
                (rs, rowNum) -> rs.getObject(1, OffsetDateTime.class).toInstant(), userId);
    }

    protected int countRefreshByHash(String tokenHash) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM refresh_tokens WHERE token_hash = ?", Integer.class, tokenHash);
    }

    protected void insertRefreshRow(long userId, String tokenHash, String expiresAtSql) {
        jdbc.update("INSERT INTO refresh_tokens (user_id, token_hash, expires_at, created_at, updated_at) "
                + "VALUES (?, ?, " + expiresAtSql + ", now(), now())", userId, tokenHash);
    }

    protected static String sha256Hex(String raw) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }

    protected static void assertIssuedAuthCookie(SetCookie cookie, long maxAgeSeconds) {
        assertThat(cookie.value()).isNotEmpty();
        assertThat(cookie.has("HttpOnly")).isTrue();
        assertThat(cookie.has("Secure")).isTrue();
        assertThat(cookie.attribute("SameSite")).isEqualTo("Lax");
        assertThat(cookie.attribute("Path")).isEqualTo("/");
        assertThat(cookie.attribute("Max-Age")).isEqualTo(String.valueOf(maxAgeSeconds));
        assertThat(cookie.has("Domain")).isFalse();
    }

    protected static void assertDeletedAuthCookie(SetCookie cookie) {
        assertThat(cookie.value()).isEmpty();
        assertThat(cookie.attribute("Max-Age")).isEqualTo("0");
        assertThat(cookie.attribute("Path")).isEqualTo("/");
        assertThat(cookie.has("Domain")).isFalse();
    }

    protected static void assertBothAuthCookiesDeleted(MvcResult result) {
        SetCookie access = SetCookie.find(result.getResponse(), "access_token")
                .orElseThrow(() -> new AssertionError("no access_token deletion cookie"));
        SetCookie refresh = SetCookie.find(result.getResponse(), "refresh_token")
                .orElseThrow(() -> new AssertionError("no refresh_token deletion cookie"));
        assertDeletedAuthCookie(access);
        assertDeletedAuthCookie(refresh);
    }
}
