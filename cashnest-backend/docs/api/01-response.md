# API 응답 형식

> `import`와 규칙에 무관한 코드는 생략했다(`// ...`).

관련 문서: [예외 코드 enum](../exception/02-exception-code.md) · [예외 처리](../exception/03-handling.md) · [입력 검증](../dto/03-validation.md)

## 핵심 규칙
1. 성공은 `SuccessResponse`, 실패는 `FailResponse`로 감싼다.
2. 두 응답 모두 `success` 필드를 두지 않는다. **성공 여부는 HTTP 상태 코드로 판단한다.**
3. 성공은 2xx, 실패는 2xx 이외다. 200에 `FailResponse`를 담지 않는다.
4. 페이지는 `PageResponse`를 `data`에 담는다. Spring `Page`를 노출하지 않는다.
5. FE는 2xx를 성공으로 처리하고, 그 외에는 `message`를 alert한다.

---

## 규칙 1. 두 record로 감싼다

✅ 올바른 예
```java
// global/response/SuccessResponse.java
public record SuccessResponse<T>(T data) {

    public static <T> SuccessResponse<T> of(T data) {
        return new SuccessResponse<>(data);
    }
}
```

```java
// global/response/FailResponse.java
public record FailResponse(String code, String message, List<Detail> details) {

    public record Detail(String field, String reason) {
    }

    public FailResponse {
        details = List.copyOf(details);
    }

    public static FailResponse of(ExceptionCode exceptionCode) {
        return of(exceptionCode, List.of());
    }

    public static FailResponse of(ExceptionCode exceptionCode, List<Detail> details) {
        return new FailResponse(exceptionCode.getCode(), exceptionCode.getMessage(), details);
    }
}
```

```java
// transaction/controller/TransactionController.java
@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    // 생성자 ...

    @GetMapping("/{id}")
    public SuccessResponse<TransactionResponse> get(
            @AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return SuccessResponse.of(transactionService.get(userId, id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SuccessResponse<TransactionResponse> create(
            @AuthenticationPrincipal Long userId, @Valid @RequestBody TransactionCreateRequest request) {
        return SuccessResponse.of(transactionService.create(userId, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT) // 본문이 없으면 204
    public void delete(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        transactionService.delete(userId, id);
    }
}
```

감싸지 않는 응답: SSE 스트림, 파일 다운로드, OAuth 리다이렉트.

```java
// ✅ 파일 다운로드는 파일을 그대로 반환한다
@GetMapping("/api/uploads/template")
public ResponseEntity<Resource> downloadTemplate() {
    // ...
}
```

❌ 금지 예
```java
// ❌ 감싸지 않고 DTO를 바로 반환
@GetMapping("/{id}")
public TransactionResponse get(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
    return transactionService.get(userId, id);
}
```

## 규칙 2. success 필드를 두지 않는다

응답 본문의 예:

✅ 성공 (200)
```json
{
  "data": {
    "id": 1,
    "type": "EXPENSE",
    "amount": 12000,
    "transactionDate": "2026-11-30",
    "categoryName": "식비",
    "memo": "점심"
  }
}
```

✅ 결과 없음 (404)
```json
{
  "code": "TRANSACTION_NOT_FOUND",
  "message": "거래를 찾을 수 없습니다.",
  "details": []
}
```

✅ 검증 실패 (400)
```json
{
  "code": "INVALID_INPUT",
  "message": "입력값을 확인해주세요.",
  "details": [{ "field": "amount", "reason": "금액은 0원보다 커야 합니다." }]
}
```

❌ 금지 예
```json
{ "success": true, "data": { "id": 1 } }
```

```java
// ❌ success 필드: HTTP 상태 코드와 중복되고, 둘이 어긋날 수 있다
public record SuccessResponse<T>(boolean success, T data) {
}
```

## 규칙 3. 상태 코드와 응답 종류를 맞춘다

✅ 올바른 예
```java
// 실패는 예외를 던진다. 핸들러가 enum의 상태 코드와 FailResponse로 응답한다
throw new ApplicationException(TransactionExceptionCode.TRANSACTION_NOT_FOUND);
```

❌ 금지 예
```java
// ❌ 200에 실패를 담음: FE가 성공으로 처리해 message가 표시되지 않는다
return ResponseEntity.ok(FailResponse.of(TransactionExceptionCode.TRANSACTION_NOT_FOUND));
```

## 규칙 4. 페이지는 PageResponse로

✅ 올바른 예
```java
// global/response/PageResponse.java
public record PageResponse<T>(List<T> items, int page, int size, long totalElements, int totalPages) {

    public PageResponse {
        items = List.copyOf(items);
    }

    public static <T> PageResponse<T> from(Page<T> source) {
        return new PageResponse<>(source.getContent(), source.getNumber(), source.getSize(),
                source.getTotalElements(), source.getTotalPages());
    }
}
```

```java
// transaction/controller/TransactionController.java
@GetMapping
public SuccessResponse<PageResponse<TransactionSummaryResponse>> search(
        @AuthenticationPrincipal Long userId,
        @Valid @ModelAttribute TransactionSearchCondition condition,
        Pageable pageable) {
    return SuccessResponse.of(transactionService.search(userId, condition, pageable));
}
```

```json
{ "data": { "items": [], "page": 0, "size": 20, "totalElements": 0, "totalPages": 0 } }
```

❌ 금지 예
```java
// ❌ Spring Page 노출: 응답 구조가 프레임워크 내부 형식에 묶인다
public SuccessResponse<Page<TransactionSummaryResponse>> search(/* ... */) {
    // ...
}
```

## 규칙 5. FE 처리 방식

- 2xx: 성공. `data`를 사용한다(204는 본문이 없다).
- 그 외: `message`를 alert한다. 화면에 다른 문구가 필요하면 `code`로 분기해 FE 문구를 쓴다.
- 401: 토큰 재발급(`/api/auth/refresh`)을 먼저 시도한다. 로그인 실패도 401이므로 `/api/auth/` 요청은 재발급 대상에서 뺀다.
- 응답이 없거나(네트워크 오류) 본문이 `FailResponse` 형식이 아니면 FE 기본 문구를 쓴다.

✅ 올바른 예
```ts
// cashnest-frontend/src/api/client.ts
const DEFAULT_MESSAGE = '일시적인 오류가 발생했습니다. 잠시 후 다시 시도해주세요.';

// FE 문구가 따로 필요한 code만 등록한다
const MESSAGE_OVERRIDES: Record<string, string> = {};

export const api = axios.create();

api.interceptors.response.use(
  (response) => response, // 2xx
  async (error) => {
    const { response, config } = error;
    const canRefresh =
      response?.status === 401 && !config.url?.startsWith('/api/auth/') && !config._retried;

    if (canRefresh) {
      config._retried = true;
      // refreshAccessToken은 이 인터셉터가 없는 axios 인스턴스를 사용한다
      const refreshed = await refreshAccessToken().then(() => true, () => false);
      if (refreshed) {
        return api(config);
      }
    }

    const code: string | undefined = response?.data?.code;
    alert((code && MESSAGE_OVERRIDES[code]) || response?.data?.message || DEFAULT_MESSAGE);
    return Promise.reject(error);
  },
);
```

❌ 금지 예
```ts
// ❌ 본문의 success 값으로 판단: 응답에 success 필드는 없다
if (!response.data.success) {
  alert(response.data.message);
}
```

```ts
// ❌ message 문구로 분기: 문구를 고치면 깨진다. code로 분기한다
if (error.response.data.message === '거래를 찾을 수 없습니다.') {
  navigate('/transactions');
}
```
