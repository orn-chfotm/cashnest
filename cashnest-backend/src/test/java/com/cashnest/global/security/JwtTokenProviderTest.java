package com.cashnest.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jayway.jsonpath.JsonPath;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;

/** PL 결정의 JWT 명세: HS256, JWT_SECRET의 UTF-8 바이트, claim sub/iat/exp, 30분. */
class JwtTokenProviderTest {

    private static final String SECRET = "test-only-provider-secret-0123456789-abcdef";
    private static final String OTHER_SECRET = "test-only-other-secret-0123456789-abcdefgh";
    // 일부러 Base64처럼 보이게 했다. 디코딩하지 않고 UTF-8 바이트 그대로 써야 한다
    private static final String BASE64_LOOKING_SECRET = "dGVzdC1vbmx5LWJhc2U2NC1zZWNyZXQ=";
    private static final Instant NOW = Instant.parse("2026-12-14T03:00:00Z");

    private static Clock clockAt(Instant instant) {
        return Clock.fixed(instant, ZoneOffset.UTC);
    }

    private static JwtTokenProvider providerAt(String secret, Instant instant) {
        return new JwtTokenProvider(secret, clockAt(instant));
    }

    private static String payloadJson(String token) {
        return new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
    }

    private static String headerJson(String token) {
        return new String(Base64.getUrlDecoder().decode(token.split("\\.")[0]), StandardCharsets.UTF_8);
    }

    @Test
    void issuedTokenAuthenticatesWithUserIdAsPrincipal() {
        JwtTokenProvider provider = providerAt(SECRET, NOW);

        Optional<Authentication> authentication = provider.authenticate(provider.issueAccessToken(42L));

        assertThat(authentication).isPresent();
        assertThat(authentication.get().getPrincipal()).isEqualTo(42L);
        assertThat(authentication.get().isAuthenticated()).isTrue();
    }

    @Test
    void tokenIsHs256WithOnlySubIatAndExpClaims() {
        String token = providerAt(SECRET, NOW).issueAccessToken(42L);

        assertThat(token.split("\\.")).hasSize(3);
        assertThat((String) JsonPath.read(headerJson(token), "$.alg")).isEqualTo("HS256");
        Map<String, Object> claims = JsonPath.read(payloadJson(token), "$");
        assertThat(claims.keySet()).containsExactlyInAnyOrder("sub", "iat", "exp");
        assertThat(claims.get("sub")).isEqualTo("42");
        assertThat(((Number) claims.get("iat")).longValue()).isEqualTo(NOW.getEpochSecond());
        assertThat(((Number) claims.get("exp")).longValue()).isEqualTo(NOW.plus(Duration.ofMinutes(30)).getEpochSecond());
    }

    @Test
    void tokenVerifiesWithRawUtf8BytesOfTheSecret() {
        JwtTokenProvider provider = new JwtTokenProvider(BASE64_LOOKING_SECRET, Clock.systemUTC());
        String token = provider.issueAccessToken(7L);

        String subject = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(BASE64_LOOKING_SECRET.getBytes(StandardCharsets.UTF_8)))
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();

        assertThat(subject).isEqualTo("7");
        assertThat(provider.authenticate(token)).isPresent();
    }

    @Test
    void tamperedSignatureIsRejected() {
        JwtTokenProvider provider = providerAt(SECRET, NOW);
        String token = provider.issueAccessToken(42L);
        assertThat(provider.authenticate(token)).isPresent();
        // 서명의 마지막 문자에는 해독할 때 버려지는 비트가 있어 바꿔도 같은 바이트일 수 있다. 첫 문자를 바꾼다
        int signatureStart = token.lastIndexOf('.') + 1;
        char first = token.charAt(signatureStart);
        String tampered = token.substring(0, signatureStart) + (first == 'A' ? 'B' : 'A')
                + token.substring(signatureStart + 1);

        assertThat(provider.authenticate(tampered)).isEmpty();
    }

    @Test
    void tamperedPayloadIsRejected() {
        JwtTokenProvider provider = providerAt(SECRET, NOW);
        String token = provider.issueAccessToken(42L);
        assertThat(provider.authenticate(token)).isPresent();
        String[] parts = token.split("\\.");
        String forgedPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                payloadJson(token).replace("\"42\"", "\"43\"").getBytes(StandardCharsets.UTF_8));

        assertThat(provider.authenticate(parts[0] + "." + forgedPayload + "." + parts[2])).isEmpty();
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        JwtTokenProvider provider = providerAt(SECRET, NOW);
        assertThat(provider.authenticate(provider.issueAccessToken(42L))).isPresent();

        String foreign = providerAt(OTHER_SECRET, NOW).issueAccessToken(42L);

        assertThat(provider.authenticate(foreign)).isEmpty();
    }

    @Test
    void tokenIsValidJustBeforeThirtyMinutesAndRejectedAfter() {
        String token = providerAt(SECRET, NOW).issueAccessToken(42L);

        assertThat(providerAt(SECRET, NOW.plus(Duration.ofMinutes(29))).authenticate(token)).isPresent();
        assertThat(providerAt(SECRET, NOW.plus(Duration.ofMinutes(31))).authenticate(token)).isEmpty();
    }

    @Test
    void emptyBlankNullAndGarbageTokensAreRejectedWithoutThrowing() {
        JwtTokenProvider provider = providerAt(SECRET, NOW);
        assertThat(provider.authenticate(provider.issueAccessToken(42L))).isPresent();

        assertThat(provider.authenticate("")).isEmpty();
        assertThat(provider.authenticate("   ")).isEmpty();
        assertThat(provider.authenticate(null)).isEmpty();
        assertThat(provider.authenticate("not-a-jwt")).isEmpty();
        assertThat(provider.authenticate("a.b.c")).isEmpty();
    }

    @Test
    void unsignedTokenIsRejected() {
        JwtTokenProvider provider = providerAt(SECRET, NOW);
        assertThat(provider.authenticate(provider.issueAccessToken(42L))).isPresent();
        String unsigned = Jwts.builder()
                .subject("42")
                .issuedAt(Date.from(NOW))
                .expiration(Date.from(NOW.plus(Duration.ofMinutes(30))))
                .compact();

        assertThat(provider.authenticate(unsigned)).isEmpty();
    }

    @Test
    void secretOfAtLeast32Utf8BytesIsAccepted() {
        assertThatCode(() -> new JwtTokenProvider("a".repeat(32), Clock.systemUTC())).doesNotThrowAnyException();
        assertThatThrownBy(() -> new JwtTokenProvider("a".repeat(31), Clock.systemUTC()))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void secretLengthIsMeasuredInBytesNotCharacters() {
        String koreanTenCharsPlusOne = "가".repeat(10) + "a"; // 11자, 31바이트
        String koreanElevenChars = "가".repeat(11); // 11자, 33바이트

        assertThatThrownBy(() -> new JwtTokenProvider(koreanTenCharsPlusOne, Clock.systemUTC()))
                .isInstanceOf(RuntimeException.class);
        assertThatCode(() -> new JwtTokenProvider(koreanElevenChars, Clock.systemUTC())).doesNotThrowAnyException();
    }

    @Test
    void emptyOrMissingSecretIsRejected() {
        assertThatThrownBy(() -> new JwtTokenProvider("", Clock.systemUTC())).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> new JwtTokenProvider(null, Clock.systemUTC())).isInstanceOf(RuntimeException.class);
    }

    @Test
    void rejectionMessageDoesNotContainTheSecret() {
        String shortSecret = "short-secret-value-do-not-leak";

        assertThatThrownBy(() -> new JwtTokenProvider(shortSecret, Clock.systemUTC()))
                .isInstanceOf(RuntimeException.class)
                .satisfies(e -> assertThat(e.getMessage()).isNotNull().doesNotContain(shortSecret));
    }
}
