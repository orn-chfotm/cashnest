package com.cashnest.user.controller;

import com.cashnest.global.response.FailResponse;
import com.cashnest.global.response.SuccessResponse;
import com.cashnest.global.security.AuthCookieFactory;
import com.cashnest.user.code.AuthExceptionCode;
import com.cashnest.user.dto.LoginRequest;
import com.cashnest.user.dto.SignupRequest;
import com.cashnest.user.dto.UserResponse;
import com.cashnest.user.service.AuthService;
import com.cashnest.user.service.TokenPair;
import com.cashnest.user.service.UserService;
import com.cashnest.global.security.CsrfCookieRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final UserService userService;
    private final AuthService authService;
    private final AuthCookieFactory cookies;

    private final CsrfCookieRepository csrfCookieRepository;

    public AuthController(UserService userService, AuthService authService, AuthCookieFactory cookies,
                          CsrfCookieRepository csrfCookieRepository) {
        this.userService = userService;
        this.authService = authService;
        this.cookies = cookies;
        this.csrfCookieRepository = csrfCookieRepository;
    }

    // Reading the token makes Spring Security write the XSRF-TOKEN cookie (the token is deferred until accessed).
    @GetMapping("/api/auth/csrf")
    public ResponseEntity<Void> csrf(CsrfToken csrfToken) {
        csrfToken.getToken();
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/auth/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public SuccessResponse<UserResponse> signup(@Valid @RequestBody SignupRequest request) {
        return SuccessResponse.of(userService.register(request.email(), request.password()));
    }

    @PostMapping("/api/auth/login")
    public ResponseEntity<Void> login(
            @Valid @RequestBody LoginRequest request,
            @CookieValue(name = AuthCookieFactory.REFRESH_TOKEN, required = false) String refreshToken,
            HttpServletRequest httpRequest) {
        TokenPair tokens = authService.login(request.email(), request.password(), refreshToken);
        // A fresh CSRF token per login; the cookie attributes come from the same repository as GET /api/auth/csrf.
        CsrfToken csrfToken = csrfCookieRepository.generateToken(httpRequest);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookies.accessToken(tokens.accessToken()).toString())
                .header(HttpHeaders.SET_COOKIE, cookies.refreshToken(tokens.refreshToken()).toString())
                .header(HttpHeaders.SET_COOKIE, csrfCookieRepository.cookie(csrfToken).toString())
                .build();
    }

    // The failure response must carry the cookie deletions, so it is built here instead of thrown as an exception.
    @PostMapping("/api/auth/refresh")
    public ResponseEntity<FailResponse> refresh(
            @CookieValue(name = AuthCookieFactory.REFRESH_TOKEN, required = false) String refreshToken) {
        return authService.refresh(refreshToken)
                .<ResponseEntity<FailResponse>>map(accessToken -> ResponseEntity.noContent()
                        .header(HttpHeaders.SET_COOKIE, cookies.accessToken(accessToken).toString())
                        .build())
                .orElseGet(() -> ResponseEntity.status(AuthExceptionCode.REFRESH_INVALID.getHttpStatus())
                        .header(HttpHeaders.SET_COOKIE, cookies.expired(AuthCookieFactory.ACCESS_TOKEN).toString())
                        .header(HttpHeaders.SET_COOKIE, cookies.expired(AuthCookieFactory.REFRESH_TOKEN).toString())
                        .body(FailResponse.of(AuthExceptionCode.REFRESH_INVALID)));
    }

    @PostMapping("/api/auth/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = AuthCookieFactory.REFRESH_TOKEN, required = false) String refreshToken) {
        authService.revoke(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookies.expired(AuthCookieFactory.ACCESS_TOKEN).toString())
                .header(HttpHeaders.SET_COOKIE, cookies.expired(AuthCookieFactory.REFRESH_TOKEN).toString())
                .build();
    }
}
