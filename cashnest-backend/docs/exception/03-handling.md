# 예외 처리

> `import`와 규칙에 무관한 코드는 생략했다(`// ...`).

관련 문서: [예외 구조](01-hierarchy.md) · [예외 코드 enum](02-exception-code.md) · [응답 형식](../api/01-response.md) · [입력 검증](../dto/03-validation.md) · [쿠키 인증](../security/01-cookie-auth.md)

## 핵심 규칙
1. 예외는 `GlobalExceptionHandler` 한 곳에서 `FailResponse`로 바꾼다.
2. Security 예외는 `AuthenticationEntryPoint`, `AccessDeniedHandler`가 같은 형식으로 응답한다.
3. 5xx는 ERROR(stack trace 포함), 404는 INFO, 나머지 4xx는 WARN으로 남긴다.
4. 단건 결과 없음은 404 예외, 목록 결과 0건은 200과 빈 목록이다.

| 예외 | 상태 | 본문 |
|---|---|---|
| `BaseException` 하위 | enum의 상태 | enum의 code, message, 예외가 가진 details(없으면 빈 배열) |
| 요청 본문 검증 실패, 쿼리 파라미터 record(`@ModelAttribute`)의 검증 실패·형식 오류 | 400 | `INVALID_INPUT` + 필드별 `details`(형식 오류의 reason은 "형식이 올바르지 않습니다.") |
| Spring MVC 표준 예외(읽을 수 없는 JSON, 본문의 enum 값 오류, `@RequestParam` 타입 변환 실패 포함) | 원래 상태 유지 | `SystemExceptionCode`(400이면 `BAD_REQUEST`, details 없음) |
| multipart 크기 초과(`MaxUploadSizeExceededException`) | 413 | `FILE_TOO_LARGE` |
| `AccessDeniedException`, `AuthenticationException` | 403 / 401 | Security 처리기로 넘김 |
| 그 밖의 `Exception` | 500 | `INTERNAL_ERROR` (고정 message) |

---

## 규칙 1. 핸들러 한 곳에서 처리한다

✅ 올바른 예
```java
// global/error/handler/GlobalExceptionHandler.java
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BaseException.class)
    public ResponseEntity<FailResponse> handleBase(BaseException e) {
        ExceptionCode code = e.getExceptionCode();
        writeLog(code.getHttpStatus(), code.getCode(), e);
        return ResponseEntity.status(code.getHttpStatus()).body(FailResponse.of(code, e.getDetails()));
    }

    // 메서드 보안 예외는 다시 던져 Security 처리기(규칙 2)가 401과 403을 구분하게 한다.
    // 이 메서드가 없으면 아래 catch-all이 500으로 처리한다.
    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    public void rethrowSecurity(RuntimeException e) {
        throw e;
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<FailResponse> handleUnexpected(Exception e) {
        ExceptionCode code = SystemExceptionCode.INTERNAL_ERROR;
        writeLog(code.getHttpStatus(), code.getCode(), e);
        return ResponseEntity.status(code.getHttpStatus()).body(FailResponse.of(code));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FailResponse.Detail> details = e.getBindingResult().getFieldErrors().stream()
                .map(error -> new FailResponse.Detail(error.getField(), reasonOf(error)))
                .toList();
        writeLog(status, SystemExceptionCode.INVALID_INPUT.getCode(), e);
        return ResponseEntity.status(status).headers(headers)
                .body(FailResponse.of(SystemExceptionCode.INVALID_INPUT, details));
    }

    // 타입 변환 실패(예: 날짜 자리에 문자)의 기본 문구에는 Java 타입명이 들어가므로 고정 문구로 바꾼다.
    private String reasonOf(FieldError error) {
        return error.isBindingFailure()
                ? "형식이 올바르지 않습니다."
                : Objects.toString(error.getDefaultMessage(), "");
    }

    // 나머지 Spring MVC 표준 예외는 모두 이 메서드를 거친다. 상태 코드는 유지하고 본문 형식만 맞춘다.
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ExceptionCode code = systemCodeOf(status);
        writeLog(status, code.getCode(), e);
        return ResponseEntity.status(status).headers(headers).body(FailResponse.of(code));
    }

    private ExceptionCode systemCodeOf(HttpStatusCode status) {
        if (status.is5xxServerError()) {
            return SystemExceptionCode.INTERNAL_ERROR;
        }
        return switch (status.value()) {
            case 404 -> SystemExceptionCode.NOT_FOUND;
            case 405 -> SystemExceptionCode.METHOD_NOT_ALLOWED;
            case 413 -> SystemExceptionCode.FILE_TOO_LARGE;
            default -> SystemExceptionCode.BAD_REQUEST;
        };
    }

    // 규칙 3
    private void writeLog(HttpStatusCode status, String code, Exception e) {
        if (status.is5xxServerError()) {
            log.error("code={}", code, e);
        } else if (status.value() == 404) {
            log.info("code={}", code);
        } else {
            log.warn("code={}", code);
        }
    }
}
```

❌ 금지 예
```java
// ❌ Controller의 try-catch: 응답 형식과 로그가 API마다 달라진다
@GetMapping("/{id}")
public ResponseEntity<?> get(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
    try {
        return ResponseEntity.ok(SuccessResponse.of(ledgerService.get(userId, id)));
    } catch (ApplicationException e) {
        return ResponseEntity.status(404).body(Map.of("error", e.getMessage()));
    }
}
```

```java
// ❌ 내부 예외 message를 그대로 응답
@ExceptionHandler(Exception.class)
public ResponseEntity<FailResponse> handle(Exception e) {
    return ResponseEntity.status(500).body(new FailResponse("ERROR", e.getMessage(), List.of()));
}
```

✅ Controller는 예외를 처리하지 않는다
```java
@GetMapping("/{id}")
public SuccessResponse<LedgerResponse> get(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
    return SuccessResponse.of(ledgerService.get(userId, id));
}
```

## 규칙 2. Security 예외는 Security 처리기가 응답한다

CSRF 확인 실패도 `AccessDeniedHandler`를 거쳐 403 `FORBIDDEN`이 된다.
Security **필터** 단계의 예외는 `@RestControllerAdvice`에 도달하지 않는다. 같은 `FailResponse`를 쓰도록 처리기를 등록한다.
JWT 필터는 토큰이 잘못돼도 예외를 던지지 않는다. 인증 정보를 설정하지 않고 다음 필터로 넘기면, 인증이 필요한 요청은 `AuthenticationEntryPoint`가 401로 응답한다.

✅ 올바른 예
```java
// global/security/SecurityResponseWriter.java
import tools.jackson.databind.ObjectMapper; // Jackson 3 (Boot 4). com.fasterxml.jackson.databind가 아니다

@Component
@RequiredArgsConstructor
public class SecurityResponseWriter {

    private final ObjectMapper objectMapper;

    public void write(HttpServletResponse response, ExceptionCode code) throws IOException {
        response.setStatus(code.getHttpStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), FailResponse.of(code));
    }
}
```

Boot 4.2는 Jackson 3을 쓴다. Spring이 등록하는 `ObjectMapper` Bean의 타입은 `tools.jackson.databind.json.JsonMapper`다. `writeValue`는 직렬화에 실패하면 unchecked `tools.jackson.core.JacksonException`을 던진다. 위 `throws IOException`은 `response.getWriter()` 때문에 필요하며, `catch (IOException e)`로는 직렬화 실패를 잡지 못한다.

```java
// global/security/RestAuthenticationEntryPoint.java
@Component
@RequiredArgsConstructor
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final SecurityResponseWriter writer;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException e) throws IOException {
        writer.write(response, SystemExceptionCode.UNAUTHORIZED);
    }
}
```

```java
// global/security/RestAccessDeniedHandler.java
@Component
@RequiredArgsConstructor
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final SecurityResponseWriter writer;

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException e) throws IOException {
        writer.write(response, SystemExceptionCode.FORBIDDEN);
    }
}
```

```java
// global/security/SecurityConfig.java
http.exceptionHandling(handling -> handling
        .authenticationEntryPoint(restAuthenticationEntryPoint)
        .accessDeniedHandler(restAccessDeniedHandler));
```

❌ 금지 예
```java
// ❌ 필터에서 커스텀 예외를 던짐: GlobalExceptionHandler가 처리하지 못한다
protected void doFilterInternal(/* ... */) {
    if (!tokenProvider.isValid(token)) {
        throw new AuthException(AuthExceptionCode.INVALID_TOKEN);
    }
}
```

로그인 API처럼 Controller 이후(Service)에서 던진 `AuthException`은 `GlobalExceptionHandler`의 `BaseException` 처리로 응답한다.

## 규칙 3. 로그 수준은 상태 코드로 정한다

"결과 없음" 같은 정상적인 상황이 ERROR 로그에 쌓이지 않게 한다. 로그는 핸들러에서 한 번만 남긴다.

✅ 올바른 예
```java
if (status.is5xxServerError()) {
    log.error("code={}", code, e);   // stack trace 포함
} else if (status.value() == 404) {
    log.info("code={}", code);
} else {
    log.warn("code={}", code);
}
```

❌ 금지 예
```java
// ❌ 던지기 전에 로그를 남김: 같은 오류가 두 번 기록되고 404도 ERROR가 된다
log.error("거래 없음 id={}", ledgerId);
throw new ApplicationException(LedgerExceptionCode.LEDGER_NOT_FOUND);
```

예외: AI 실행기는 호출마다 기능·결과·걸린 시간을 INFO 한 줄로 남긴다([AI 호출](../ai/01-ai-call.md) 규칙 7). AI 실패 예외에는 cause가 없어([예외 구조](01-hierarchy.md) 규칙 3) 핸들러의 ERROR 로그만으로는 실패 종류를 알 수 없기 때문이다.

예외: 업로드 파일을 읽지 못했을 때는 던지기 전에 파일 종류와 예외 클래스 이름을 WARN 한 줄로 남긴다. cause를 넘기지 않아([예외 구조](01-hierarchy.md) 규칙 3) 핸들러의 로그에는 `UPLOAD_FILE_UNREADABLE`만 나오기 때문이다.

## 규칙 4. 단건 없음은 404, 목록 0건은 200

다른 사용자의 리소스도 같은 404로 응답한다. 403으로 응답하면 리소스가 존재한다는 사실이 드러난다.

✅ 올바른 예
```java
// 단건: 없으면 예외 → 404
return ledgerQueryRepository.findDetail(ledgerId, userId)
        .map(LedgerResponse::from)
        .orElseThrow(() -> new ApplicationException(LedgerExceptionCode.LEDGER_NOT_FOUND));
```

```java
// 목록: 0건이어도 그대로 반환 → 200, items: []
return PageResponse.from(ledgerQueryRepository.search(userId, condition, pageable));
```

❌ 금지 예
```java
// ❌ 빈 목록을 예외로 처리: 검색 결과가 없을 때마다 FE에 alert가 뜬다
if (result.isEmpty()) {
    throw new ApplicationException(LedgerExceptionCode.LEDGER_NOT_FOUND);
}
```
