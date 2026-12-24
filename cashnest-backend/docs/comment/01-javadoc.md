# Javadoc

> `import`와 규칙에 무관한 코드는 생략했다(`// ...`). 주석 언어는 [주석 언어 규칙](../../../.claude/docs/ai-process/05-code-language.md)을 따른다. 아래 예시는 그 기준(설명은 한글, 코드 식별자·기술 용어는 영어)으로 썼다.

관련 문서: [Swagger 문서화](../api/02-swagger.md) · [예외 코드 enum](../exception/02-exception-code.md)

## 핵심 규칙
1. Javadoc은 이름과 시그니처만으로 알 수 없는 것이 있을 때 쓴다: 업무 규칙, 부수 효과, null·빈 값의 의미, 정렬, 던지는 오류 코드.
2. 대상별 기준은 규칙 2의 표를 따른다. service의 public 메서드는 반드시 쓴다.
3. 오류는 `@throws`에 예외 클래스와 오류 코드를 함께 쓴다. `@param`, `@return`은 이름으로 알 수 없을 때만 쓴다.
4. controller 메서드에는 Javadoc을 쓰지 않는다. API 설명은 swagger 어노테이션이 맡는다.
5. 이름을 다시 말하는 Javadoc, getter·생성자 Javadoc, `@author`·`@since`·`@version`은 쓰지 않는다.

---

## 규칙 1. 쓰는 내용

- 첫 문장은 무엇을 하는지 한 문장으로 쓴다("~한다."). 짧으면 한 줄 `/** ... */`로 쓴다.
- 코드 식별자는 `{@code ...}`, 다른 클래스·메서드는 `{@link ...}`로 쓴다.
- 구현 순서를 나열하지 않는다. 메서드 안의 구현 이유는 줄 주석(`//`)으로 그 줄 위에 쓴다.

✅ 올바른 예
```java
/** 사용자의 거래 1건을 카테고리·태그와 함께 조회한다. 태그마다 쿼리를 따로 실행하지 않는다. */
Optional<Ledger> findOwnedWithDetails(Long userId, Long id);
```

❌ 금지 예
```java
/**
 * 거래를 조회한다.
 * @param userId 사용자 id
 * @param id 거래 id
 * @return 거래
 */
Optional<Ledger> findOwnedWithDetails(Long userId, Long id); // ❌ 이름과 타입을 다시 말할 뿐이다
```

## 규칙 2. 대상별 기준

| 대상 | 기준 |
|---|---|
| controller | 클래스·메서드 모두 쓰지 않는다. `@Tag`, `@Operation`이 맡는다([Swagger 문서화](../api/02-swagger.md)) |
| service public 메서드 | 반드시 쓴다. 업무 규칙과 `@throws`(오류 코드) |
| repository 직접 작성 메서드(`*QueryRepository`) | 쓴다. 조건·정렬·null 의미, bulk 연산의 부수 효과 |
| Spring Data 파생 쿼리(`findByIdAndUserId` 등) | 쓰지 않는다. 이름이 쿼리다 |
| DTO record | 클래스에 어느 API의 무엇인지 한 줄(예: `GET /api/ledgers의 조회 조건`). 필드 설명은 `@Schema`로 쓴다 |
| Entity·도메인 객체 | 무엇을 나타내는지 이름으로 알 수 없으면 클래스에 한 줄. 상태 변경 메서드는 규칙이 있을 때 쓴다 |
| 오류 코드 enum | 쓰지 않는다. `message`가 설명이다 |
| 설정·보안 클래스 | 왜 필요한지, 무엇을 정하는지 클래스에 한 줄 |
| private 메서드 | 쓰지 않는다. 필요하면 줄 주석 |

✅ 올바른 예
```java
// ledger/service/LedgerService.java
/**
 * 거래를 요청 내용으로 전체 교체하고 태그 연결을 다시 맞춘다.
 *
 * @throws ApplicationException {@code LEDGER_NOT_FOUND}: 거래가 없거나 다른 사용자의 거래일 때,
 *         {@code CATEGORY_NOT_FOUND}: 카테고리가 없거나 다른 사용자의 카테고리일 때(처리 중 삭제 포함),
 *         {@code LEDGER_CATEGORY_TYPE_MISMATCH}: 거래 유형과 카테고리 유형이 다를 때
 */
@Transactional
public LedgerResponse update(Long userId, Long id, LedgerRequest request) {
    // ...
}
```

```java
// ledger/dto/LedgerSearchCondition.java
/** GET /api/ledgers의 조회 조건. 주지 않은 값은 null이다(page, size, sort는 기본값). */
public record LedgerSearchCondition(/* ... */) {
}
```

❌ 금지 예
```java
// ❌ controller에 Javadoc: @Operation과 같은 내용을 두 곳에서 관리한다
/** 거래를 등록한다. */
@Operation(summary = "거래 등록", description = "로그인한 사용자의 거래를 등록한다.")
@PostMapping
public SuccessResponse<LedgerResponse> create(/* ... */) {
    // ...
}
```

```java
// ❌ getter Javadoc
/** 금액을 반환한다. */
public long getAmount() {
    return amount;
}
```

## 규칙 3. @throws, @param, @return

- `@throws`: 던지는 예외 클래스 하나에 오류 코드를 모두 쓴다. 코드마다 조건을 쓴다. 오류 코드 목록은 그 메서드가 직접 던지거나 호출한 메서드가 던져 그대로 나가는 것을 모두 포함한다.
- `@param`: null을 허용하는지, 정규화됐다고 가정하는지처럼 이름으로 알 수 없을 때만 쓴다.
- `@return`: 빈 `Optional`·빈 목록의 의미처럼 이름으로 알 수 없을 때만 쓴다.

✅ 올바른 예
```java
/**
 * refresh token으로 새 access token을 만든다.
 *
 * @param refreshToken 요청의 refresh_token 쿠키 값. 없으면 null
 * @return 새 access token. refresh token이 없거나, 모르는 값이거나, 만료됐으면 빈 값
 */
public Optional<String> refresh(String refreshToken) {
    // ...
}
```

❌ 금지 예
```java
/**
 * @throws ApplicationException 오류가 나면
 */
// ❌ 어떤 오류 코드가 언제 나는지 알 수 없다
```

## 규칙 4. swagger 설명과 나누기

| | swagger 어노테이션 | Javadoc |
|---|---|---|
| 읽는 사람 | API를 호출하는 쪽(FE) | BE 코드를 고치는 사람 |
| 쓰는 곳 | controller, DTO 필드 | service, repository, domain, DTO 클래스 |
| 내용 | 상태 코드, 오류 `code`, 요청·응답 필드의 의미 | 업무 규칙, 트랜잭션·부수 효과, 던지는 오류 코드와 조건 |

- 같은 문장을 두 곳에 복사하지 않는다. 오류 코드는 양쪽에 나오지만 swagger는 HTTP 상태와 함께, Javadoc은 던지는 조건과 함께 쓴다.
