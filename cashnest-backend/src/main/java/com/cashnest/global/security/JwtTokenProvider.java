package com.cashnest.global.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenProvider {

    private static final int MIN_SECRET_BYTES = 32;
    private static final Duration ACCESS_TOKEN_LIFETIME = Duration.ofMinutes(30);

    private final SecretKey key;
    private final Clock clock;

    public JwtTokenProvider(@Value("${cashnest.jwt.secret}") String secret, Clock clock) {
        // 메시지에 비밀값이 절대 들어가면 안 된다
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT secret must be at least " + MIN_SECRET_BYTES + " bytes in UTF-8");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.clock = clock;
    }

    public String issueAccessToken(Long userId) {
        Instant now = clock.instant();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ACCESS_TOKEN_LIFETIME)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /** 토큰이 없거나, 형식이 잘못됐거나, 서명이 없거나, 서명이 틀렸거나, 만료됐으면 빈 값을 돌려준다. 예외를 던지지 않는다. */
    public Optional<Authentication> authenticate(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Jws<Claims> jws = Jwts.parser()
                    .verifyWith(key)
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(token);
            if (!Jwts.SIG.HS256.getId().equals(jws.getHeader().getAlgorithm())) {
                return Optional.empty();
            }
            Long userId = Long.valueOf(jws.getPayload().getSubject());
            return Optional.of(UsernamePasswordAuthenticationToken.authenticated(userId, null, List.of()));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
