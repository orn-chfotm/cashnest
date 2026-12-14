package com.cashnest.global.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Component;

/**
 * XSRF-TOKEN cookie readable by JavaScript, kept as long as the refresh token. Loading and generating are delegated
 * to CookieCsrfTokenRepository. Saving writes the Set-Cookie header directly: CookieCsrfTokenRepository passes
 * SameSite as a Servlet 6 cookie attribute, which MockMvc does not render into the header.
 */
@Component
public class CsrfCookieRepository implements CsrfTokenRepository {

    private static final String COOKIE_NAME = "XSRF-TOKEN";
    private static final Duration COOKIE_AGE = Duration.ofDays(14);

    private final CookieCsrfTokenRepository delegate = CookieCsrfTokenRepository.withHttpOnlyFalse();

    @Override
    public CsrfToken generateToken(HttpServletRequest request) {
        return delegate.generateToken(request);
    }

    @Override
    public void saveToken(CsrfToken token, HttpServletRequest request, HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie(token).toString());
    }

    /** The single place that defines the cookie attributes. A ResponseEntity overwrites Set-Cookie headers already added to the response, so a controller adds this cookie to the entity instead of calling saveToken. */
    public ResponseCookie cookie(CsrfToken token) {
        return ResponseCookie.from(COOKIE_NAME, token != null ? token.getToken() : "")
                .httpOnly(false)
                .secure(true)
                .sameSite("Lax")
                .path("/")
                .maxAge(token != null ? COOKIE_AGE : Duration.ZERO)
                .build();
    }

    @Override
    public CsrfToken loadToken(HttpServletRequest request) {
        return delegate.loadToken(request);
    }
}
