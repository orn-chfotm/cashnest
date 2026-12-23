# 쿠키 인증 (BE)

> `import`와 규칙에 무관한 코드는 생략했다(`// ...`). 코드의 Spring Security 설정은 첫 구현 때 설치한 버전에서 확인한다.

관련 문서: [아키텍처 인증 흐름](../../../docs/project/02-architecture.md) · [FE 쿠키 인증](../../../cashnest-frontend/docs/auth/01-cookie-auth.md) · [예외 처리](../exception/03-handling.md)

## 핵심 규칙
1. Access·Refresh Token은 `HttpOnly`, `Secure`, `SameSite=Lax` 쿠키로만 발급한다.
2. 응답 본문에 토큰을 넣지 않는다.
3. JWT 필터는 `access_token` 쿠키를 읽고 서명과 만료를 검증한다.
4. 로그아웃·탈퇴 때 요청 쿠키에 해당하는 `refresh_tokens` 행을 삭제하고 쿠키를 삭제한다.
5. CSRF 보호를 끄지 않는다.

---

## 규칙 1. 쿠키 속성

| 쿠키 | 토큰 수명 | 쿠키 Max-Age | Path |
|---|---|---|---|
| `access_token` | 30분 | 29분 | `/` |
| `refresh_token` | 14일 | 14일 | `/` |

- `access_token` 쿠키는 토큰보다 1분 먼저 만료시킨다. FE는 쿠키가 없으면 재발급하므로, 쿠키가 남아 있는데 토큰이 만료된 상황을 줄인다.
- `refresh_token`의 `Path`가 `/`인 이유는 FE의 `proxy.ts`가 화면 요청에서 읽어야 하기 때문이다. 대신 모든 요청에 전송된다.
- `Domain`은 지정하지 않는다. 브라우저는 FE 주소 하나로 요청한다.

✅ 올바른 예
```java
// global/security/AuthCookieFactory.java
@Component
public class AuthCookieFactory {

    private static final Duration ACCESS_COOKIE_AGE = Duration.ofMinutes(29);
    private static final Duration REFRESH_COOKIE_AGE = Duration.ofDays(14);

    public ResponseCookie accessToken(String token) {
        return create("access_token", token, ACCESS_COOKIE_AGE);
    }

    public ResponseCookie refreshToken(String token) {
        return create("refresh_token", token, REFRESH_COOKIE_AGE);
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
```

❌ 금지 예
```java
// ❌ HttpOnly, Secure, SameSite가 없다
ResponseCookie.from("access_token", token).path("/").build();
```

## 규칙 2. 응답 본문에 토큰을 넣지 않는다

로그인과 재발급은 204와 `Set-Cookie`로 응답한다.

✅ 올바른 예
```java
// user/controller/AuthController.java
@PostMapping("/api/auth/login")
public ResponseEntity<Void> login(@Valid @RequestBody LoginRequest request) {
    TokenPair tokens = authService.login(request);
    return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, cookies.accessToken(tokens.accessToken()).toString())
            .header(HttpHeaders.SET_COOKIE, cookies.refreshToken(tokens.refreshToken()).toString())
            .build();
}
```

❌ 금지 예
```java
// ❌ 본문의 토큰은 화면의 JavaScript가 읽을 수 있다
return SuccessResponse.of(tokens);
```

## 규칙 3. 필터는 쿠키의 토큰을 검증한다

토큰이 없거나 잘못돼도 필터에서 예외를 던지지 않는다([Security 예외 처리](../exception/03-handling.md)). `Authorization` 헤더 방식은 쓰지 않는다.

✅ 올바른 예
```java
// global/security/JwtCookieAuthenticationFilter.java
@Override
protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                FilterChain chain) throws ServletException, IOException {
    Cookie cookie = WebUtils.getCookie(request, "access_token");
    if (cookie != null) {
        tokenProvider.authenticate(cookie.getValue()) // 서명·만료 검증 실패면 Optional.empty()
                .ifPresent(SecurityContextHolder.getContext()::setAuthentication);
    }
    chain.doFilter(request, response);
}
```

❌ 금지 예
```java
// ❌ 서명을 검증하지 않고 내용만 해석: 바꾼 토큰이 통과한다
Long userId = decodeWithoutVerification(cookie.getValue());
```

## 규칙 4. 로그아웃은 DB 무효화와 쿠키 삭제

삭제 쿠키는 발급할 때와 같은 이름과 `Path`를 쓴다. 이미 복사된 Access Token은 만료까지 유효하다([아키텍처 §9-7](../../../docs/project/02-architecture.md) 결정). JWT 필터에 DB 조회를 추가하지 않는다.

✅ 올바른 예
```java
@PostMapping("/api/auth/logout")
public ResponseEntity<Void> logout(@CookieValue(name = "refresh_token", required = false) String refreshToken) {
    authService.revoke(refreshToken);
    return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, cookies.expired("access_token").toString())
            .header(HttpHeaders.SET_COOKIE, cookies.expired("refresh_token").toString())
            .build();
}
```

❌ 금지 예
```java
// ❌ 쿠키만 삭제: 이미 유출된 Refresh Token은 계속 쓸 수 있다
return ResponseEntity.noContent()
        .header(HttpHeaders.SET_COOKIE, cookies.expired("refresh_token").toString())
        .build();
```

### Refresh Token 저장

정책은 [아키텍처 §4.0·§4.3](../../../docs/project/02-architecture.md)을 따른다.

- 생성: `SecureRandom` 32바이트 → Base64URL, 패딩 없음
- 저장: SHA-256 16진수를 `token_hash`에 저장한다. 원문은 저장하지 않는다.
- 조회: `token_hash`로 찾은 뒤 `expires_at`이 현재보다 뒤인지 확인한다.
- 교체 없음: 재발급은 `access_token` 쿠키만 `Set-Cookie`로 보낸다.
- 로그인 때 이전 쿠키의 행과 같은 사용자의 만료 행을 삭제한다.

❌ 금지 예
```java
// ❌ 원문 저장: DB가 유출되면 토큰을 그대로 쓸 수 있다
refreshTokenRepository.save(RefreshToken.create(userId, rawToken, expiresAt));
```

```java
// ❌ BCrypt로 해시: 같은 값도 매번 다른 해시가 되어 token_hash로 조회할 수 없다
String tokenHash = passwordEncoder.encode(rawToken);
```

## 규칙 5. CSRF 보호를 유지한다

> ⚠ 검증 전: 아래 설정 예제의 동작. "CSRF 보호를 끄지 않는다"는 확정 규칙이다. 상태 표기는 [검증 상태 표기](../../../docs/README.md)를 따른다.

Spring Security의 SPA 설정을 쓴다. FE는 `XSRF-TOKEN` 쿠키를 읽어 `X-XSRF-TOKEN` 헤더로 보낸다. 로그인과 재발급 요청도 확인 대상이다. 실패하면 `AccessDeniedHandler`를 거쳐 403 `FORBIDDEN`으로 응답한다.

`XSRF-TOKEN` 쿠키는 Refresh Token과 같은 기간 유지해야 한다. 브라우저를 닫을 때 사라지는 기본 쿠키라면, 다시 열었을 때 `proxy.ts`의 재발급이 CSRF 확인에 실패한다.

✅ 올바른 예
```java
// global/security/SecurityConfig.java
CookieCsrfTokenRepository csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
csrfRepository.setCookieCustomizer(cookie -> cookie
        .secure(true)
        .sameSite("Lax")
        .maxAge(Duration.ofDays(14)));

http.csrf(csrf -> csrf.spa().csrfTokenRepository(csrfRepository))
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
```

첫 구현 때 확인할 것(동작을 확인하기 전에는 완료로 보지 않는다):
- [FE 쿠키 인증의 확인 목록](../../../cashnest-frontend/docs/auth/01-cookie-auth.md)의 연속 흐름·401·재발급 실패·동시 재발급을 BE와 함께 확인
- `spa()`와 저장소 설정을 함께 적용했을 때의 동작과 쿠키 속성
- CSRF 쿠키가 최초로 발급되는 시점, 로그인·로그아웃 뒤 새 쿠키가 발급되는지
- `STATELESS` 설정에서 OAuth2 로그인의 인가 요청 상태를 보관하는 방법
- Next.js를 거칠 때 OAuth2 redirect URI가 FE 주소가 되도록 하는 forwarded header 설정

❌ 금지 예
```java
// ❌ 쿠키 인증에서 CSRF를 끔
http.csrf(csrf -> csrf.disable());
```
