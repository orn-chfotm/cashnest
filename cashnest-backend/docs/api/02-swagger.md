# Swagger(OpenAPI) 문서화

> `import`와 규칙에 무관한 코드는 생략했다(`// ...`).
> 확인: springdoc-openapi 3.2.1에서 아래 생성 결과를 확인했다(규칙 8 확인 결과).

관련 문서: [API 계약](../../../docs/project/03-api-contract.md) · [응답 형식](01-response.md) · [예외 코드 enum](../exception/02-exception-code.md) · [쿠키 인증](../security/01-cookie-auth.md) · [Javadoc](../comment/01-javadoc.md)

## 핵심 규칙
1. controller 메서드마다 `@Operation(summary, description)`과 `@ApiResponses`를 단다. HTTP 메서드와 경로는 Spring 매핑에서 생성되므로 `method`를 쓰지 않는다.
2. 상태 코드와 오류 `code`는 [API 계약](../../../docs/project/03-api-contract.md)의 해당 API 오류 목록과 같게 쓴다. 다르면 고르지 않고 보고한다.
3. 실패 응답의 스키마는 `FailResponse`다. 예외 클래스를 스키마로 쓰지 않는다.
4. 성공 응답에는 `content`를 쓰지 않는다. 반환 타입(`SuccessResponse<T>`)에서 스키마가 생성된다.
5. 공통 오류(401 `UNAUTHORIZED`, 403 `FORBIDDEN`, 500 `INTERNAL_ERROR`)는 `global/config/OpenApiConfig`가 붙인다. 메서드에는 그 API에서만 나는 오류를 쓴다.
6. controller 클래스에 `@Tag`를 단다. 로그인이 필요한 controller에는 `@SecurityRequirement(name = "cookieAuth")`를 단다.
7. 파라미터와 DTO 필드는 `@Parameter`, `@Schema`로 설명한다. 검증 어노테이션이 이미 나타내는 제약은 설명에 반복하지 않는다.
8. 생성 결과를 `/v3/api-docs` 테스트로 확인한다.
9. 문서화 문자열(`@Tag`, `@Operation`, `@ApiResponse`, `@Parameter`, `@Schema`의 설명)의 언어는 [주석 언어 규칙](../../../.claude/docs/ai-process/05-code-language.md)을 따른다. 적용 예는 규칙 9.

---

## 규칙 1. @Operation과 @ApiResponses

- `summary`: 화면 목록에 보이는 짧은 이름(명사형). `description`: 무엇을 하는지 한 문장("~한다.").
- 성공 응답도 `@ApiResponse`로 상태 코드와 설명을 쓴다. 204는 본문이 없으므로 결과(쿠키 설정·삭제 등)를 설명에 쓴다.
- 오류 설명은 `` `코드`: 조건 `` 형식이다. `@ApiResponses`는 상태 코드마다 하나만 남으므로(같은 코드를 두 번 쓰면 뒤의 것만 남는다) 같은 상태의 오류가 여럿이면 한 설명에 함께 쓴다.
- 400은 그 API에서 나는 것만 쓴다: `@Valid` 요청이면 `INVALID_INPUT`, 도메인 400 코드(`LEDGER_CATEGORY_TYPE_MISMATCH` 등). 프레임워크가 내는 `BAD_REQUEST`(JSON 형식 오류 등), 경로 없음 404 `NOT_FOUND`, 405는 메서드마다 쓰지 않는다.

✅ 올바른 예
```java
// user/controller/AuthController.java
@Tag(name = "인증", description = "가입, 로그인, 토큰 재발급, 로그아웃")
@RestController
public class AuthController {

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
        // ...
    }
}
```

```java
// category/controller/CategoryController.java  (같은 상태의 오류가 여럿)
@Operation(summary = "카테고리 삭제", description = "카테고리를 삭제한다. 그 카테고리를 쓰는 거래는 옮기거나 함께 삭제한다.")
@ApiResponses({
        @ApiResponse(responseCode = "204", description = "삭제 성공"),
        @ApiResponse(responseCode = "404",
                description = "`CATEGORY_NOT_FOUND`: 카테고리가 없거나 다른 사용자의 카테고리다. "
                        + "`CATEGORY_MOVE_TARGET_NOT_FOUND`: 거래를 옮길 카테고리가 없다.",
                content = @Content(schema = @Schema(implementation = FailResponse.class)))
        // 400, 409 ...
})
@DeleteMapping("/{id}")
public void delete(/* ... */) {
    // ...
}
```

❌ 금지 예
```java
// ❌ method는 @PostMapping과 중복이다. 설명이 영어다. 예외 클래스는 실제 응답 본문이 아니다
@Operation(method = "POST", summary = "get new Token", description = "Reissue access token using refresh token")
@ApiResponses(value = {
        @ApiResponse(responseCode = "401", description = "토큰 인증 실패",
                content = @Content(schema = @Schema(implementation = AuthException.class)))
})
```

```java
// ❌ 같은 상태 코드를 두 번 쓰면 앞의 것이 사라진다
@ApiResponse(responseCode = "404", description = "`CATEGORY_NOT_FOUND`: ...", content = /* ... */)
@ApiResponse(responseCode = "404", description = "`CATEGORY_MOVE_TARGET_NOT_FOUND`: ...", content = /* ... */)
```

## 규칙 2. 실패 응답의 스키마는 FailResponse

실패 본문은 `GlobalExceptionHandler`·Security 핸들러가 만드는 `FailResponse`(`code`, `message`, `details`)다([응답 형식](01-response.md)). 예외 클래스를 스키마로 쓰면 `exceptionCode`, `stackTrace`, `cause` 같은 필드가 문서에 나와 실제 응답과 다르다.

✅ 올바른 예
```java
@ApiResponse(responseCode = "404", description = "`LEDGER_NOT_FOUND`: 거래가 없거나 다른 사용자의 거래다.",
        content = @Content(schema = @Schema(implementation = FailResponse.class)))
```

❌ 금지 예
```java
// ❌ 예외 클래스: 응답 본문 구조가 아니다
content = @Content(schema = @Schema(implementation = ApplicationException.class))
```

`FailResponse`, `SuccessResponse`, `PageResponse`의 필드에도 `@Schema(description)`을 단다(규칙 7).

## 규칙 3. 성공 응답은 반환 타입에서 생성한다

- 200·201: `responseCode`와 `description`만 쓴다. springdoc이 `SuccessResponse<LedgerResponse>`에서 `data`의 타입이 정해진 스키마(이름 예: `SuccessResponseLedgerResponse`)를 만든다.
- 페이지: `SuccessResponse<PageResponse<LedgerResponse>>`를 그대로 반환한다. 별도 선언이 없다.
- 204: `void` + `@ResponseStatus(HttpStatus.NO_CONTENT)` 또는 `ResponseEntity<Void>`. 본문 스키마가 없다.
- `POST /api/auth/refresh`는 `ResponseEntity<FailResponse>`를 반환하지만 `@ApiResponses`에 204·401만 선언하면 생성 문서에 200이 생기지 않는다(규칙 8 확인 결과). 문서 때문에 반환 타입을 바꾸지 않는다.

✅ 올바른 예
```java
@Operation(summary = "거래 등록", description = "로그인한 사용자의 거래를 등록한다.")
@ApiResponses({
        @ApiResponse(responseCode = "201", description = "등록 성공"),
        @ApiResponse(responseCode = "400",
                description = "`INVALID_INPUT`: 입력값 검증 실패(`details`에 필드별 이유). "
                        + "`LEDGER_CATEGORY_TYPE_MISMATCH`: 거래 유형과 카테고리 유형이 다르다.",
                content = @Content(schema = @Schema(implementation = FailResponse.class))),
        @ApiResponse(responseCode = "404", description = "`CATEGORY_NOT_FOUND`: 카테고리가 없거나 다른 사용자의 카테고리다.",
                content = @Content(schema = @Schema(implementation = FailResponse.class)))
})
@PostMapping
@ResponseStatus(HttpStatus.CREATED)
public SuccessResponse<LedgerResponse> create(/* ... */) {
    // ...
}
```

❌ 금지 예
```java
// ❌ 제네릭 정보가 사라져 data가 타입 없는 object로 나온다
@ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = SuccessResponse.class)))
```

```java
// ❌ 문서만을 위한 응답 클래스: 실제 반환 타입과 따로 관리되어 어긋난다
public record LedgerSuccessResponse(LedgerResponse data) {
}
```

## 규칙 4. 공통 오류는 OpenApiConfig가 붙인다

| 상태 | `code` | 붙는 operation | 응답을 만드는 곳 |
|---|---|---|---|
| 401 | `UNAUTHORIZED` | security requirement가 있는 operation | `RestAuthenticationEntryPoint` |
| 403 | `FORBIDDEN` | GET이 아닌 모든 operation(`/api/auth/**` 포함) | CSRF 검사 실패, `RestAccessDeniedHandler` |
| 500 | `INTERNAL_ERROR` | 모든 operation | `GlobalExceptionHandler` |

- 메서드에 같은 상태 코드가 이미 있으면 메서드 쪽을 남긴다(`putIfAbsent`). 예: `POST /api/auth/refresh`의 401 `AUTH_REFRESH_INVALID`.
- 공통 오류를 메서드마다 다시 쓰지 않는다.

✅ 올바른 예
```java
// global/config/OpenApiConfig.java
@Configuration
@SecurityScheme(name = "cookieAuth", type = SecuritySchemeType.APIKEY,
        in = SecuritySchemeIn.COOKIE, paramName = "access_token")
public class OpenApiConfig {

    private static final String FAIL_SCHEMA = "FailResponse";

    @Bean
    public OpenApiCustomizer commonErrorResponses() {
        return openApi -> {
            openApi.getComponents().getSchemas()
                    .putAll(ModelConverters.getInstance().read(FailResponse.class));
            openApi.getPaths().values().forEach(path -> path.readOperationsMap().forEach((method, operation) -> {
                ApiResponses responses = operation.getResponses();
                if (operation.getSecurity() != null && !operation.getSecurity().isEmpty()) {
                    responses.putIfAbsent("401", fail("`UNAUTHORIZED`: 로그인이 필요하다."));
                }
                if (method != PathItem.HttpMethod.GET) {
                    responses.putIfAbsent("403", fail("`FORBIDDEN`: CSRF token이 없거나 맞지 않는다."));
                }
                responses.putIfAbsent("500", fail("`INTERNAL_ERROR`: 서버 오류"));
            }));
        };
    }

    private ApiResponse fail(String description) {
        Schema<?> schema = new Schema<>().$ref("#/components/schemas/" + FAIL_SCHEMA);
        return new ApiResponse().description(description)
                .content(new Content().addMediaType("application/json", new MediaType().schema(schema)));
    }
}
```
`OpenApiConfig`는 `global`에 있으므로 도메인 패키지를 import하지 않는다. 여기의 `ApiResponse`·`Content`·`Schema`는 `io.swagger.v3.oas.models`의 모델 클래스다(어노테이션과 이름이 같다).

❌ 금지 예
```java
// ❌ 메서드마다 공통 오류를 반복: 18개 API에 같은 줄이 늘고, 하나를 빠뜨려도 알 수 없다
@ApiResponse(responseCode = "401", description = "`UNAUTHORIZED`: ...", content = /* ... */)
@ApiResponse(responseCode = "403", description = "`FORBIDDEN`: ...", content = /* ... */)
@ApiResponse(responseCode = "500", description = "`INTERNAL_ERROR`: ...", content = /* ... */)
```

## 규칙 5. @Tag와 @SecurityRequirement

| controller | `@Tag(name)` | `@SecurityRequirement` |
|---|---|---|
| `AuthController` | 인증 | 없음 |
| `UserController` | 사용자 | `cookieAuth` |
| `CategoryController` | 카테고리 | `cookieAuth` |
| `LedgerController` | 거래 | `cookieAuth` |
| `TagController` | 태그 | `cookieAuth` |
| `StatisticsController` | 통계 | `cookieAuth` |
| `AiUsageController` | AI | `cookieAuth` |

- 새 controller는 이 표에 행을 더하는 제안과 함께 만든다. 도메인 이름은 [요구사항 용어](../../../docs/project/01-requirements.md)를 따른다.
- `cookieAuth`는 `access_token` 쿠키 인증을 문서에 표시하기 위한 것이다. Swagger UI의 Authorize로는 쿠키를 넣을 수 없다(브라우저 제한). 같은 주소에서 로그인 API를 실행하면 브라우저가 쿠키를 저장해 이후 요청에 보낸다.
- Swagger UI에서 GET이 아닌 요청을 실행하려면 CSRF 헤더 설정(`springdoc.swagger-ui.csrf.*`)이 필요하다. 이 문서의 범위가 아니며 필요하면 제안한다.

✅ 올바른 예
```java
@Tag(name = "거래", description = "거래 등록·조회·수정·삭제·검색")
@SecurityRequirement(name = "cookieAuth")
@RestController
@RequestMapping("/api/ledgers")
public class LedgerController {
    // ...
}
```

❌ 금지 예
```java
// ❌ 메서드마다 @SecurityRequirement: 빠뜨리면 그 API만 401이 문서에서 빠진다
@SecurityRequirement(name = "cookieAuth")
@GetMapping("/{id}")
public SuccessResponse<LedgerResponse> get(/* ... */) {
    // ...
}
```

## 규칙 6. @Parameter

- `@PathVariable`: `@Parameter(description = "거래 id")`.
- `@ModelAttribute` 조회 조건 record: `@ParameterObject`(`org.springdoc.core.annotations`)를 붙여 필드를 query 파라미터로 하나씩 표시한다. 필드 설명은 record의 `@Schema`로 쓴다(규칙 7).
- `@CookieValue`: 쿠키 이름과 의미를 설명한다(규칙 1 예).
- `@AuthenticationPrincipal Long userId`는 springdoc이 자동으로 숨긴다. 아무것도 붙이지 않는다.
- `CsrfToken` 파라미터는 자동으로 숨겨지지 않는다. 항상 `@Parameter(hidden = true)`를 붙인다.

✅ 올바른 예
```java
@GetMapping
public SuccessResponse<PageResponse<LedgerResponse>> search(
        @AuthenticationPrincipal Long userId,
        @ParameterObject @Valid @ModelAttribute LedgerSearchCondition condition) {
    // ...
}

@GetMapping("/{id}")
public SuccessResponse<LedgerResponse> get(
        @AuthenticationPrincipal Long userId, @Parameter(description = "거래 id") @PathVariable Long id) {
    // ...
}

@GetMapping("/api/auth/csrf")
public ResponseEntity<Void> csrf(@Parameter(hidden = true) CsrfToken csrfToken) {
    // ...
}
```

❌ 금지 예
```java
// ❌ userId를 파라미터로 설명: 클라이언트가 보내는 값이 아니다(인증 쿠키에서 꺼낸다)
@Parameter(description = "사용자 id") @AuthenticationPrincipal Long userId

// ❌ hidden이 없으면 csrfToken이 클라이언트가 보내는 파라미터처럼 문서에 나온다
public ResponseEntity<Void> csrf(CsrfToken csrfToken)
```

## 규칙 7. DTO의 @Schema

- record component에 `@Schema(description, example)`을 단다.
- `description`은 이름만으로 알 수 없는 것만 쓴다: 단위(원), 형식(yyyy-MM-dd, yyyy-MM), null·빈 값의 의미, 정렬, 정규화. 이름으로 충분한 필드는 `example`만 쓴다.
- 요청 DTO 필드에는 `example`을 단다(Swagger UI의 실행 기본값이 된다). 문자열 외 타입도 문자열로 쓴다(`example = "12000"`).
- 필수·길이·범위는 springdoc이 검증 어노테이션(`@NotNull`, `@Size`, `@Min`, `@Max`)에서 생성하므로 설명에 반복하지 않는다. enum 값 목록도 자동으로 나온다.
- 클래스 `@Schema(description)`은 쓰지 않는다. 어느 API의 DTO인지는 Javadoc 한 줄로 쓴다([Javadoc](../comment/01-javadoc.md)).
- 요청 본문 DTO(`@RequestBody`)의 `@AssertTrue` 검증 메서드에는 `@Schema(hidden = true)`를 붙인다. 붙이지 않으면 `isLedgerDateInRange()`가 `ledgerDateInRange` 속성으로 나와 요청 필드처럼 보인다. 검증 동작은 바뀌지 않는다(Bean Validation은 `@AssertTrue`만 본다).
- `@ParameterObject` 조회 조건 record의 `@AssertTrue` 메서드에는 붙이지 않는다. record 필드만 query 파라미터가 되므로 노출되지 않는다(`OpenApiDocsTest`가 `GET /api/ledgers`로 확인한다).

✅ 올바른 예
```java
// ledger/dto/LedgerRequest.java
public record LedgerRequest(
        @Schema(example = "EXPENSE")
        @NotNull(message = "거래 유형을 선택해주세요.")
        CategoryType type,

        @Schema(description = "금액(원)", example = "12000")
        @NotNull(message = "금액을 입력해주세요.")
        @Min(value = 1, message = "금액은 0원보다 커야 합니다.")
        @Max(value = 10_000_000_000L, message = "금액은 100억 원 이하로 입력해주세요.")
        Long amount,

        @Schema(description = "메모. 공백만 입력하면 null로 저장한다.", example = "점심")
        @Size(max = 200, message = "메모는 {max}자 이하로 입력해주세요.")
        String memo
        // ...
) {
}
```

```java
// ledger/dto/LedgerRequest.java
@Schema(hidden = true)
@AssertTrue(message = "거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다.")
public boolean isLedgerDateInRange() {
    // ...
}
```

❌ 금지 예
```java
// ❌ 검증 제약을 설명에 반복: 검증 값을 바꾸면 설명과 어긋난다
@Schema(description = "금액. 필수, 1 이상 100억 이하")
Long amount
```

```java
// ❌ hidden이 없으면 ledgerDateInRange가 요청 속성으로 나와 Swagger UI 실행 기본값에도 들어간다
@AssertTrue(message = "...")
public boolean isLedgerDateInRange()
```

## 규칙 8. 생성 결과 확인

`src/test/java/com/cashnest/global/config/OpenApiDocsTest.java`(`ApiTestSupport` 상속)에서 `GET /v3/api-docs`의 JSON을 확인한다. 테스트를 먼저 쓰고(red) 어노테이션과 `OpenApiConfig`를 추가한다(green). 미디어 타입 키는 springdoc 기본값(`*/*` 또는 `application/json`)을 실제 응답에서 확인해 맞춘다(확인 결과: 성공 `*/*`, 선언한 실패 응답 `application/json`).

| 확인 | 기대 |
|---|---|
| 오류 스키마 | `GET /api/ledgers/{id}`의 404 schema `$ref`가 `#/components/schemas/FailResponse` |
| 성공 스키마 | `GET /api/ledgers/{id}`의 200 schema가 `data` 속성이 `LedgerResponse`인 스키마. `GET /api/ledgers` 200의 `data`가 `PageResponse` 형식 |
| 공통 오류 | `POST /api/ledgers`에 401·403·500. `GET /api/ledgers`에 401·500이 있고 403이 없다. `POST /api/auth/login`에 403·500이 있고 공통 401이 없다 |
| 메서드 선언 유지 | `POST /api/auth/refresh`의 401 설명이 `AUTH_REFRESH_INVALID` |
| 204 | `DELETE /api/ledgers/{id}`의 204에 content가 없다. `POST /api/auth/refresh`에 200이 없다 |
| 숨김 | `GET /api/ledgers/{id}`의 parameters에 `userId`가 없다. `GET /api/auth/csrf`에 `csrfToken`이 없다 |
| query 펼침 | `GET /api/ledgers`의 parameters에 조건 필드(예: `type`, `page`)가 하나씩 있다 |
| 검증 제약 | `LedgerRequest` 스키마의 `amount`에 `minimum` 1, `maximum` 10000000000이 있고 `required`에 `type`이 있다 |
| 검증 메서드(요청 본문) | `LedgerRequest` 스키마의 properties에 `ledgerDateInRange`가 없다 |
| 검증 메서드(query) | `GET /api/ledgers`의 parameters에 `dateRangeValid`·`sortValid`가 없다 |
| 보안 표시 | `GET /api/ledgers`의 `security`에 `cookieAuth`가 있고 `POST /api/auth/login`에는 없다 |
| 태그 이름 | tags의 name에 `사용자`가 있고 `회원`이 없다 |

- `prod` 프로파일은 API 문서·Swagger UI를 끈다(`application-prod.yml`, [스택 문서 §4 확인 결과](../01-stack-and-structure.md)). 이 테스트는 테스트 프로파일에서 실행한다.
- 화면 확인: `local` 프로파일로 실행한 뒤 `http://127.0.0.1:8080/swagger-ui/index.html`(8080을 쓸 수 없으면 `--server.port`로 바꾼다)에서 태그 6개와 각 API의 응답 코드를 본다.

### 확인 결과

- 버전: `springdoc-openapi-starter-webmvc-ui` 3.2.1(`build.gradle.kts`의 `springdocVersion`).
- 방법:
  1. `OpenApiDocsTest` 11개(위 표 항목). red `1bc02c5`에서 첫 9개 중 7개가 실패했고(성공 스키마·검증 제약은 springdoc 기본으로 통과) 구현 뒤 통과했다. query 검증 메서드 단언은 `175aa77`에서 더했고 처음부터 통과했다. `175aa77`에서 `./gradlew build` 종료 0, 446 tests 실패 0.
  2. `local` 프로파일, 포트 8081로 `8e88f1b`를 실행해 `GET /v3/api-docs` 200, `GET /swagger-ui/index.html` 200을 확인했다.

| 항목 | 결과 |
|---|---|
| 성공 스키마 | `data`가 `LedgerResponse`. 페이지는 `PageResponse`(`items`·`page`·`size`·`totalElements`·`totalPages`) |
| 공통 오류 | security operation에 401, GET이 아닌 operation에 403, 모든 operation에 500. 메서드 선언이 우선한다(login 401 `AUTH_INVALID_CREDENTIALS`, refresh 401 `AUTH_REFRESH_INVALID`). category·statistics에도 붙는다 |
| 204 | `DELETE /api/ledgers/{id}` 204에 content가 없고 `POST /api/auth/refresh`에 200이 없다 |
| Security 파라미터 | `@AuthenticationPrincipal Long userId`는 자동으로 숨겨진다. `CsrfToken`은 숨겨지지 않아 `@Parameter(hidden = true)`가 필요했다 |
| query 펼침 | `@ParameterObject`로 `from`·`to`·`type`·`categoryId`·`tagId`·`keyword`·`page`·`size`·`sort`가 하나씩 나온다 |
| 검증 제약 | `amount`에 `minimum` 1, `maximum` 10000000000, `required`에 `type` |
| 검증 메서드(요청 본문) | `LedgerRequest.isLedgerDateInRange`가 `ledgerDateInRange` 속성으로 나와 `@Schema(hidden = true)`로 숨겼다 |
| 검증 메서드(query) | `LedgerSearchCondition.isDateRangeValid`·`isSortValid`는 hidden 없이도 파라미터로 나오지 않는다. `@ParameterObject`는 record 필드만 파라미터로 만든다. 다른 쿼리 객체 4개(`CategoryListQuery`, `CategoryDeleteQuery`, `TagSearchCondition`, `DailySummaryQuery`)에는 검증 메서드가 없다 |
| 보안 표시 | `GET /api/ledgers`에 `cookieAuth`가 있고 `POST /api/auth/login`에는 없다 |
| 미디어 타입 | 성공 `*/*`, 선언한 실패 `application/json` |
| 배열 example | `LedgerRequest.tags` example이 `["점심","회사"]` 배열로 생성된다 |
| 화면 | operation 18, 태그 6(거래, 카테고리, 인증, 사용자, 태그, 통계), securitySchemes `cookieAuth`(사용자 태그 이름은 용어 통일 병합 `2e05435`에서 바꿨다. 화면은 다시 확인하지 않았고 이름은 `OpenApiDocsTest`가 확인한다) |

확인 범위 밖: 로그인한 뒤 Swagger UI에서 실제 요청을 실행하는 것(규칙 5의 쿠키·CSRF 안내)은 확인하지 않았다. 생성 문서의 내용만 확인했다.

## 규칙 9. 문서화 문자열의 언어 (적용 예)

언어 기준은 [주석 언어 규칙](../../../.claude/docs/ai-process/05-code-language.md)에 있다. 이 절은 swagger 어노테이션에 적용한 예만 보여준다. 영어로 남기는 것: controller·클래스 이름, refresh token·access token·CSRF·JWT 같은 기술 용어, 코드 식별자·필드명·오류 코드.

✅ 올바른 예
```java
@Tag(name = "인증", description = "가입, 로그인, 토큰 재발급, 로그아웃")
@Operation(summary = "토큰 재발급", description = "refresh token으로 새 access token을 발급한다.")
@ApiResponse(responseCode = "401", description = "`AUTH_REFRESH_INVALID`: refresh token이 없거나 만료됐다.", /* ... */)
@Parameter(description = "refresh token 쿠키(HttpOnly). 브라우저가 자동으로 보낸다.")
@Schema(description = "조회할 월(yyyy-MM). 없으면 이번 달", example = "2026-12")
```

❌ 금지 예
```java
@Tag(name = "Auth", description = "Authentication APIs")                    // ❌ 영어 문장
@Operation(summary = "get new Token", description = "Reissue access token") // ❌ 영어 문장
@ApiResponse(responseCode = "401", description = "인증 실패", /* ... */)       // ❌ 오류 코드가 없어 어느 오류인지 모른다
```
