package com.cashnest.user.service;

import com.cashnest.global.error.exception.AuthException;
import com.cashnest.global.security.JwtTokenProvider;
import com.cashnest.user.code.AuthExceptionCode;
import com.cashnest.user.domain.RefreshToken;
import com.cashnest.user.domain.User;
import com.cashnest.user.repository.RefreshTokenRepository;
import com.cashnest.user.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AuthService {

    private static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(14);
    private static final int REFRESH_TOKEN_BYTES = 32;

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserRepository userRepository, RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder, JwtTokenProvider tokenProvider, Clock clock) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.clock = clock;
    }

    /** previousRefreshToken is the raw refresh_token cookie of the request (may be null). */
    @Transactional
    public TokenPair login(String email, String rawPassword, String previousRefreshToken) {
        User user = userRepository.findByEmail(email)
                .filter(found -> passwordEncoder.matches(rawPassword, found.getPasswordHash()))
                .orElseThrow(() -> new AuthException(AuthExceptionCode.INVALID_CREDENTIALS));

        if (previousRefreshToken != null && !previousRefreshToken.isBlank()) {
            refreshTokenRepository.deleteByTokenHash(hash(previousRefreshToken));
        }
        Instant now = clock.instant();
        refreshTokenRepository.deleteByUserIdAndExpiresAtBefore(user.getId(), now);

        String rawRefreshToken = newRawRefreshToken();
        refreshTokenRepository.save(
                RefreshToken.create(user.getId(), hash(rawRefreshToken), now.plus(REFRESH_TOKEN_LIFETIME)));
        return new TokenPair(tokenProvider.issueAccessToken(user.getId()), rawRefreshToken);
    }

    /** Returns a new access token, or empty when the refresh token is missing, unknown or expired. */
    public Optional<String> refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        return refreshTokenRepository.findByTokenHash(hash(rawRefreshToken))
                .filter(stored -> stored.getExpiresAt().isAfter(now))
                .map(stored -> tokenProvider.issueAccessToken(stored.getUserId()));
    }

    @Transactional
    public void revoke(String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokenRepository.deleteByTokenHash(hash(rawRefreshToken));
        }
    }

    private String newRawRefreshToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
