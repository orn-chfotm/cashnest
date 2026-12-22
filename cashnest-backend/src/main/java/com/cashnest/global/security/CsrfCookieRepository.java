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
 * JavaScript가 읽을 수 있는 XSRF-TOKEN 쿠키로, refresh token과 같은 기간 유지한다. 조회와 생성은
 * CookieCsrfTokenRepository에 위임한다. 저장은 Set-Cookie 헤더를 직접 쓴다. CookieCsrfTokenRepository는
 * SameSite를 Servlet 6 쿠키 속성으로 넘기는데, MockMvc는 이를 헤더에 출력하지 않기 때문이다.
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

    /** 쿠키 속성을 정의하는 단 한 곳. ResponseEntity는 응답에 이미 추가된 Set-Cookie 헤더를 덮어쓰므로, controller는 saveToken을 호출하지 않고 이 쿠키를 entity에 추가한다. */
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
