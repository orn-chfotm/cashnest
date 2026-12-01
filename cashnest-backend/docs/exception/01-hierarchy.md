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
3. 원인 예외가 있으면 cause로 넘긴다.
4. `SecurityException`이라는 이름은 쓰지 않는다.

| 위치 | 내용 |
|---|---|
| `global/error/code/` | `ExceptionCode`, `SystemExceptionCode` |
| `global/error/exception/` | `BaseException`, `ApplicationException`, `AuthException` |
| `global/error/handler/` | `GlobalExceptionHandler` |
| `<domain>/code/` | 도메인 예외 enum (`TransactionExceptionCode` 등) |

---

## 규칙 1. BaseException을 상속한다

`BaseException`이 `ExceptionCode`를 보관하므로 [핸들러](03-handling.md)가 한 곳에서 처리한다.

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
throw new ApplicationException(TransactionExceptionCode.TRANSACTION_NOT_FOUND);

throw new ApplicationException(CategoryExceptionCode.CATEGORY_NOT_FOUND);

throw new AuthException(AuthExceptionCode.INVALID_CREDENTIALS);
```

```java
// Optional과 함께
Transaction target = transactionRepository.findByIdAndUserId(transactionId, userId)
        .orElseThrow(() -> new ApplicationException(TransactionExceptionCode.TRANSACTION_NOT_FOUND));
```

❌ 금지 예
```java
// ❌ 코드마다 예외 클래스를 만듦: 클래스가 계속 늘어난다
public class TransactionNotFoundException extends ApplicationException {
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
    return parser.parse(file);
} catch (IOException e) {
    throw new ApplicationException(UploadExceptionCode.UPLOAD_FILE_UNREADABLE, e);
}
```

❌ 금지 예
```java
// ❌ 원인을 버림: 로그에서 실패 이유를 찾을 수 없다
} catch (IOException e) {
    throw new ApplicationException(UploadExceptionCode.UPLOAD_FILE_UNREADABLE);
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
