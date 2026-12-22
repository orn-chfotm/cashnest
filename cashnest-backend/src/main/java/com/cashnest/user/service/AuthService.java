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

    /**
     * 이메일과 비밀번호를 확인하고 access token과 새 refresh token을 발급한다. 요청에 이전 refresh token이 있으면 폐기하고,
     * 이 회원의 만료된 refresh token을 정리한다. refresh token은 해시만 저장한다.
     *
     * @param previousRefreshToken 요청의 refresh_token 쿠키 값. 없으면 null
     * @throws AuthException {@code AUTH_INVALID_CREDENTIALS}: 이메일이 없거나 비밀번호가 맞지 않을 때
     */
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

    /**
     * refresh token으로 새 access token을 만든다.
     *
     * @param rawRefreshToken 요청의 refresh_token 쿠키 값. 없으면 null
     * @return 새 access token. refresh token이 없거나, 모르는 값이거나, 만료됐으면 빈 값
     */
    public Optional<String> refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        return refreshTokenRepository.findByTokenHash(hash(rawRefreshToken))
                .filter(stored -> stored.getExpiresAt().isAfter(now))
                .map(stored -> tokenProvider.issueAccessToken(stored.getUserId()));
    }

    /** refresh token을 폐기한다. 값이 없거나 저장돼 있지 않아도 오류 없이 끝난다. */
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
