# 예외 코드 enum

> `import`는 생략했다. 아래 코드 목록은 예시이며, 도메인을 구현할 때 필요한 값을 추가한다.

관련 문서: [예외 구조](01-hierarchy.md) · [예외 처리](03-handling.md)

## 핵심 규칙
1. 모든 예외 enum은 `ExceptionCode` interface를 구현한다.
2. 시스템 공통 코드는 `global/error/code/SystemExceptionCode`에, 도메인 코드는 `<domain>/code/`에 둔다.
3. 값은 `HttpStatus`, `code`, `message`를 가진다.
4. `code`는 전체에서 고유하며 배포 후에는 바꾸지 않는다. 시스템 공통은 `<REASON>`, 도메인은 `<DOMAIN>_<REASON>` 형식이다. FE에 나가는 값이므로 BE 내부 구성을 드러내지 않는다.
5. `message`는 FE가 그대로 alert할 수 있는 한국어 문장이다. 내부 정보를 넣지 않는다.

로그 수준은 enum에 두지 않고 [핸들러](03-handling.md)가 상태 코드로 정한다.

---

## 규칙 1. ExceptionCode interface를 구현한다

✅ 올바른 예
```java
// global/error/code/ExceptionCode.java
public interface ExceptionCode {

    HttpStatus getHttpStatus();

    String getCode();

    String getMessage();
}
```

❌ 금지 예
```java
// ❌ interface를 구현하지 않음: BaseException에 전달할 수 없다
public enum BudgetExceptionCode {
    BUDGET_NOT_FOUND
}
```

## 규칙 2. 공통 코드와 도메인 코드를 나눈다

특정 도메인에 속하지 않는 오류만 `SystemExceptionCode`에 둔다.

✅ 올바른 예 (시스템 공통)
```java
// global/error/code/SystemExceptionCode.java
public enum SystemExceptionCode implements ExceptionCode {

    INVALID_INPUT(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "입력값을 확인해주세요."),
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "잘못된 요청입니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "로그인이 필요합니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "FORBIDDEN", "접근 권한이 없습니다."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "NOT_FOUND", "요청한 경로를 찾을 수 없습니다."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "지원하지 않는 요청 방식입니다."),
    FILE_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "FILE_TOO_LARGE", "파일이 너무 큽니다. 사진은 10MB, 엑셀·CSV는 5MB까지 올릴 수 있습니다."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "일시적인 오류가 발생했습니다. 잠시 후 다시 시도해주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;

    SystemExceptionCode(HttpStatus httpStatus, String code, String message) {
        this.httpStatus = httpStatus;
        this.code = code;
        this.message = message;
    }

    @Override
    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    @Override
    public String getCode() {
        return code;
    }

    @Override
    public String getMessage() {
        return message;
    }
}
```

✅ 올바른 예 (도메인)
```java
// ledger/code/LedgerExceptionCode.java
public enum LedgerExceptionCode implements ExceptionCode {

    LEDGER_NOT_FOUND(HttpStatus.NOT_FOUND, "LEDGER_NOT_FOUND", "거래를 찾을 수 없습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;

    LedgerExceptionCode(HttpStatus httpStatus, String code, String message) {
        this.httpStatus = httpStatus;
        this.code = code;
        this.message = message;
    }

    // getHttpStatus, getCode, getMessage 구현 ...
}
```

같은 방식으로 작성하는 다른 도메인 enum의 값:

```java
// category/code/CategoryExceptionCode.java
CATEGORY_NOT_FOUND(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND", "카테고리를 찾을 수 없습니다.")

// user/code/AuthExceptionCode.java
INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "AUTH_INVALID_CREDENTIALS", "이메일 또는 비밀번호가 올바르지 않습니다.")

// upload/code/UploadExceptionCode.java
UPLOAD_FILE_UNREADABLE(HttpStatus.BAD_REQUEST, "UPLOAD_FILE_UNREADABLE", "파일을 읽을 수 없습니다. 파일이 깨졌거나 암호가 걸려 있지 않은지 확인해주세요.")
```

❌ 금지 예
```java
// ❌ 도메인 코드를 공통 enum에 추가: 공통 파일이 모든 도메인의 수정 지점이 된다
public enum SystemExceptionCode implements ExceptionCode {
    INVALID_INPUT(/* ... */),
    LEDGER_NOT_FOUND(/* ... */),
    CATEGORY_NOT_FOUND(/* ... */);
}
```

## 규칙 3. HTTP 상태는 실제 결과에 맞춘다

FE는 2xx만 성공으로 처리한다([응답 형식](../api/01-response.md)). 예외 코드에는 2xx를 지정하지 않는다.

| 상황 | 상태 |
|---|---|
| 입력값·형식 오류 | 400 |
| 인증 실패, 로그인 필요 | 401 |
| 권한 없음 | 403 |
| 단건 결과 없음 (다른 사용자의 리소스 포함) | 404 |
| 중복 등 현재 상태와 충돌 | 409 |
| 파일 크기 초과 | 413 |
| 호출 한도 초과 (AI) | 429 |
| 외부 AI 응답 실패 (시간 초과, 제공자 오류, 컨텍스트 초과, 잘린 응답, 거부, 응답 형식 오류, 빈 결과) | 503 |
| 서버의 처리 대기 자리가 없음, 엑셀을 읽을 차례가 오지 않음 (업로드) | 503 |
| 서버 오류 | 500 |

✅ 올바른 예
```java
LEDGER_NOT_FOUND(HttpStatus.NOT_FOUND, "LEDGER_NOT_FOUND", "거래를 찾을 수 없습니다.")
AI_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE", "AI 응답을 받지 못했습니다. 잠시 후 다시 시도해주세요.")
```

❌ 금지 예
```java
// ❌ 예외에 200 지정: FE가 성공으로 처리해 message가 표시되지 않는다
LEDGER_NOT_FOUND(HttpStatus.OK, "LEDGER_NOT_FOUND", "거래를 찾을 수 없습니다.")
```

## 규칙 4. code는 고유하고 바꾸지 않는다

FE가 `code`로 분기할 수 있다. 문구(`message`)는 바꿀 수 있지만 `code`는 계약이다.
`code`는 응답으로 FE에 나가므로 `COMMON`, `SYSTEM` 같은 BE의 분류 방식이나 클래스·패키지 이름을 넣지 않는다.

✅ 올바른 예
```java
// 시스템 공통: 원인만 표현한다
INVALID_INPUT(HttpStatus.BAD_REQUEST, "INVALID_INPUT", "입력값을 확인해주세요.")

// 도메인: 대상 리소스와 원인을 표현한다
CATEGORY_NOT_FOUND(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND", "카테고리를 찾을 수 없습니다.")
```

❌ 금지 예
```java
// ❌ BE의 분류 방식이 FE 응답에 드러난다
INVALID_INPUT(HttpStatus.BAD_REQUEST, "COMMON_INVALID_INPUT", "입력값을 확인해주세요.")
```

```java
// ❌ 도메인 enum에서 대상 리소스를 생략: 공통 코드 NOT_FOUND와 겹친다
CATEGORY_NOT_FOUND(HttpStatus.NOT_FOUND, "NOT_FOUND", "카테고리를 찾을 수 없습니다.")
```

## 규칙 5. message는 사용자에게 보여줄 문장이다

SQL, 클래스명, 스택 정보, 이메일·이름 같은 식별 정보를 넣지 않는다. 디버깅 정보는 cause와 로그에 남긴다.

✅ 올바른 예
```java
UPLOAD_FILE_UNREADABLE(HttpStatus.BAD_REQUEST, "UPLOAD_FILE_UNREADABLE", "파일을 읽을 수 없습니다. 파일이 깨졌거나 암호가 걸려 있지 않은지 확인해주세요.")
```

❌ 금지 예
```java
// ❌ 내부 정보 노출. 사용자가 이해할 수도 없다
UPLOAD_FILE_UNREADABLE(HttpStatus.BAD_REQUEST, "UPLOAD_FILE_UNREADABLE", "IOException at ExcelParser: stream closed")
```
