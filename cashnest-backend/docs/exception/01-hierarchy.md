# 예외 구조

> `import`와 규칙에 무관한 코드는 생략했다(`// ...`).

관련 문서: [예외 코드 enum](02-exception-code.md) · [예외 처리](03-handling.md)

```
RuntimeException
└─ BaseException (abstract, ExceptionCode 보유)
   ├─ ApplicationException   # 업무 규칙 위반, 결과 없음
   └─ AuthException          # 인증·인가
```

## 핵심 규칙
1. 커스텀 예외는 모두 `RuntimeException`을 상속한 `BaseException`의 하위 클래스다.
2. 예외 정보의 차이는 클래스가 아니라 **전달하는 enum**으로 표현한다.
3. 원인 예외가 있으면 cause로 넘긴다. 예외: AI 호출 실패와 업로드 파일 읽기 실패는 cause를 넘기지 않는다(아래 규칙 3).
4. `SecurityException`이라는 이름은 쓰지 않는다.

| 위치 | 내용 |
|---|---|
| `global/error/code/` | `ExceptionCode`, `SystemExceptionCode` |
| `global/error/exception/` | `BaseException`, `ApplicationException`, `AuthException` |
| `global/error/handler/` | `GlobalExceptionHandler` |
| `<domain>/code/` | 도메인 예외 enum (`LedgerExceptionCode` 등) |

---

## 규칙 1. BaseException을 상속한다

`BaseException`이 `ExceptionCode`를 보관하므로 [핸들러](03-handling.md)가 한 곳에서 처리한다. 여러 행을 한 번에 다루는 요청에서 어느 행이 잘못됐는지 알려야 하면 `ApplicationException(ExceptionCode, List<FailResponse.Detail>)`로 details를 함께 넘긴다. 넘기지 않으면 빈 목록이다. details에도 내부 정보를 넣지 않는다.

✅ 올바른 예
```java
// global/error/exception/BaseException.java
public abstract class BaseException extends RuntimeException {

    private final ExceptionCode exceptionCode;

    protected BaseException(ExceptionCode exceptionCode) {
        super(exceptionCode.getMessage());
        this.exceptionCode = exceptionCode;
    }

    protected BaseException(ExceptionCode exceptionCode, Throwable cause) {
        super(exceptionCode.getMessage(), cause);
        this.exceptionCode = exceptionCode;
    }

    public ExceptionCode getExceptionCode() {
        return exceptionCode;
    }
}
```

```java
// global/error/exception/ApplicationException.java
public class ApplicationException extends BaseException {

    public ApplicationException(ExceptionCode exceptionCode) {
        super(exceptionCode);
    }

    public ApplicationException(ExceptionCode exceptionCode, Throwable cause) {
        super(exceptionCode, cause);
    }
}
```

```java
// global/error/exception/AuthException.java
public class AuthException extends BaseException {

    public AuthException(ExceptionCode exceptionCode) {
        super(exceptionCode);
    }

    public AuthException(ExceptionCode exceptionCode, Throwable cause) {
        super(exceptionCode, cause);
    }
}
```

❌ 금지 예
```java
// ❌ BaseException을 거치지 않음: 핸들러가 상태 코드와 code를 알 수 없어 500이 된다
public class BudgetException extends RuntimeException {
}
```

## 규칙 2. 차이는 enum으로 전달한다

✅ 올바른 예
```java
throw new ApplicationException(LedgerExceptionCode.LEDGER_NOT_FOUND);

throw new ApplicationException(CategoryExceptionCode.CATEGORY_NOT_FOUND);

throw new AuthException(AuthExceptionCode.INVALID_CREDENTIALS);
```

```java
// Optional과 함께
Ledger target = ledgerRepository.findByIdAndUserId(ledgerId, userId)
        .orElseThrow(() -> new ApplicationException(LedgerExceptionCode.LEDGER_NOT_FOUND));
```

❌ 금지 예
```java
// ❌ 코드마다 예외 클래스를 만듦: 클래스가 계속 늘어난다
public class LedgerNotFoundException extends ApplicationException {
    // ...
}
```

```java
// ❌ 문자열 message 전달: 상태 코드와 code가 없고 문구가 코드 곳곳에 흩어진다
throw new RuntimeException("거래를 찾을 수 없습니다.");
```

```java
// ❌ null 반환으로 실패를 알림
return null;
```

## 규칙 3. 원인 예외는 cause로 넘긴다

✅ 올바른 예
```java
try {
    saved = userRepository.saveAndFlush(user);
} catch (DataIntegrityViolationException e) {
    throw new ApplicationException(UserExceptionCode.EMAIL_DUPLICATED, e);
}
```

❌ 금지 예
```java
// ❌ 원인을 버림: 어떤 예외에서 바뀐 것인지 알 수 없다
} catch (DataIntegrityViolationException e) {
    throw new ApplicationException(UserExceptionCode.EMAIL_DUPLICATED);
}
```

예외: AI 호출 실패(503 `AI_UNAVAILABLE`)는 원래 예외를 cause로 넘기지 않는다. 원래 예외의 메시지에 응답 원문이나 프롬프트 일부가 들어갈 수 있고, 핸들러가 5xx를 stack trace와 함께 남기기 때문이다. 실패 이유는 AI 실행기가 기능·실패 종류(`TIMEOUT`, `PROVIDER_ERROR`, `CONTEXT_EXCEEDED`, `TRUNCATED`, `FILTERED`, `INVALID_FORMAT`, `EMPTY`)·걸린 시간으로 한 줄 남긴다(원문 없음).

✅ 올바른 예
```java
} catch (AiCallException e) {
    log.info("ai call feature={} result={} elapsedMs={}", feature, e.kind(), elapsedMs);
    throw new ApplicationException(AiExceptionCode.AI_UNAVAILABLE);
}
```

❌ 금지 예
```java
// ❌ 원래 예외를 cause로 넘김: 핸들러의 ERROR 로그에 응답 원문이 섞일 수 있다
} catch (AiCallException e) {
    throw new ApplicationException(AiExceptionCode.AI_UNAVAILABLE, e);
}
```

예외: 업로드한 파일을 읽다 난 예외(400 `UPLOAD_FILE_UNREADABLE`)도 cause로 넘기지 않는다. 예외 메시지에 파일의 내용(거래 내역, 가게 이름)이 들어갈 수 있기 때문이다. 대신 파일 종류와 예외의 클래스 이름만 WARN 한 줄로 남긴다([업로드 처리](../upload/01-upload-processing.md) 규칙 9).

✅ 올바른 예
```java
} catch (IOException | RuntimeException e) {
    log.warn("upload file unreadable sourceType={} exception={}", sourceType, e.getClass().getSimpleName());
    throw new ApplicationException(UploadExceptionCode.UPLOAD_FILE_UNREADABLE);
}
```

❌ 금지 예
```java
// ❌ 메시지를 남기거나 cause로 넘김: 파일 내용이 로그에 섞일 수 있다
} catch (IOException | RuntimeException e) {
    log.warn("upload file unreadable: {}", e.getMessage());
    throw new ApplicationException(UploadExceptionCode.UPLOAD_FILE_UNREADABLE, e);
}
```

## 규칙 4. SecurityException이라는 이름은 쓰지 않는다

`java.lang.SecurityException`은 `import` 없이 쓸 수 있다. 같은 이름의 클래스를 만들면 `import`를 빠뜨렸을 때 `catch`가 컴파일 오류 없이 Java 예외를 잡는다. 인증·인가 예외는 `AuthException`을 쓴다.

✅ 올바른 예
```java
} catch (AuthException e) {
    // ...
}
```

❌ 금지 예
```java
// ❌ java.lang.SecurityException과 이름이 겹친다
public class SecurityException extends BaseException {
    // ...
}
```
