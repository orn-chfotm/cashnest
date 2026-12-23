package com.cashnest.global.security;

import java.time.Duration;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** access token·refresh token 쿠키를 같은 속성(HttpOnly, Secure, SameSite=Lax, Path=/)으로 만든다. 삭제 쿠키도 같은 속성이어야 지워진다. */
@Component
public class AuthCookieFactory {

    public static final String ACCESS_TOKEN = "access_token";
    public static final String REFRESH_TOKEN = "refresh_token";

    private static final Duration ACCESS_COOKIE_AGE = Duration.ofMinutes(29);
    private static final Duration REFRESH_COOKIE_AGE = Duration.ofDays(14);

    public ResponseCookie accessToken(String token) {
        return create(ACCESS_TOKEN, token, ACCESS_COOKIE_AGE);
    }

    public ResponseCookie refreshToken(String token) {
        return create(REFRESH_TOKEN, token, REFRESH_COOKIE_AGE);
    }

    public ResponseCookie expired(String name) {
        return create(name, "", Duration.ZERO);
    }

    private ResponseCookie create(String name, String value, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Lax")
                .path("/")
                .maxAge(maxAge)
                .build();
    }
}
