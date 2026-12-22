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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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

@Tag(name = "인증", description = "회원가입, 로그인, token 재발급, 로그아웃")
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
    @Operation(summary = "CSRF 쿠키 발급", description = "CSRF token을 XSRF-TOKEN 쿠키로 발급한다. 쿠키가 없으면 가입·로그인 전에 호출한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "발급 성공. XSRF-TOKEN 쿠키를 설정한다.")
    })
    @GetMapping("/api/auth/csrf")
    public ResponseEntity<Void> csrf(@Parameter(hidden = true) CsrfToken csrfToken) {
        csrfToken.getToken();
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "회원가입", description = "이메일과 비밀번호로 회원을 만든다. 로그인 쿠키는 발급하지 않는다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "가입 성공"),
            @ApiResponse(responseCode = "400", description = "`INVALID_INPUT`: 입력값 검증 실패(`details`에 필드별 이유).",
                    content = @Content(schema = @Schema(implementation = FailResponse.class))),
            @ApiResponse(responseCode = "409", description = "`USER_EMAIL_DUPLICATED`: 이미 가입된 이메일이다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @PostMapping("/api/auth/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public SuccessResponse<UserResponse> signup(@Valid @RequestBody SignupRequest request) {
        return SuccessResponse.of(userService.register(request.email(), request.password()));
    }

    @Operation(summary = "로그인", description = "이메일과 비밀번호를 확인하고 access token, refresh token, CSRF 쿠키를 발급한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "204",
                    description = "로그인 성공. access_token, refresh_token, XSRF-TOKEN 쿠키를 설정한다."),
            @ApiResponse(responseCode = "400", description = "`INVALID_INPUT`: 입력값 검증 실패(`details`에 필드별 이유).",
                    content = @Content(schema = @Schema(implementation = FailResponse.class))),
            @ApiResponse(responseCode = "401",
                    description = "`AUTH_INVALID_CREDENTIALS`: 이메일 또는 비밀번호가 올바르지 않다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @PostMapping("/api/auth/login")
    public ResponseEntity<Void> login(
            @Valid @RequestBody LoginRequest request,
            @Parameter(description = "이전 로그인의 refresh token 쿠키(HttpOnly). 있으면 폐기하고 새로 발급한다. 브라우저가 자동으로 보낸다.")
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
    @Operation(summary = "토큰 재발급", description = "refresh token으로 새 access token을 발급한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "재발급 성공. access_token 쿠키를 새로 설정한다."),
            @ApiResponse(responseCode = "401",
                    description = "`AUTH_REFRESH_INVALID`: refresh token이 없거나 만료됐다. 두 인증 쿠키를 삭제한다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @PostMapping("/api/auth/refresh")
    public ResponseEntity<FailResponse> refresh(
            @Parameter(description = "refresh token 쿠키(HttpOnly). 브라우저가 자동으로 보낸다.")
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

    @Operation(summary = "로그아웃", description = "refresh token을 폐기하고 인증 쿠키를 삭제한다. access token이 만료돼도 호출할 수 있다.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "로그아웃 성공. refresh token이 없거나 이미 폐기됐어도 같다. 두 인증 쿠키를 삭제한다.")
    })
    @PostMapping("/api/auth/logout")
    public ResponseEntity<Void> logout(
            @Parameter(description = "refresh token 쿠키(HttpOnly). 브라우저가 자동으로 보낸다.")
            @CookieValue(name = AuthCookieFactory.REFRESH_TOKEN, required = false) String refreshToken) {
        authService.revoke(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookies.expired(AuthCookieFactory.ACCESS_TOKEN).toString())
                .header(HttpHeaders.SET_COOKIE, cookies.expired(AuthCookieFactory.REFRESH_TOKEN).toString())
                .build();
    }
}
