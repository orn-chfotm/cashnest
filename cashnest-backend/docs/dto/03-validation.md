# DTO 입력 검증

> 예시의 필드와 제한 값(글자 수, 금액 범위 등)은 설명용이다. 실제 값은 요구사항을 따른다. `import`와 규칙에 무관한 코드는 생략했다(`// ...`).
> 어노테이션은 `jakarta.validation` 패키지를 쓴다(`jakarta.validation.Valid`, `jakarta.validation.constraints.*`).

관련 문서: [DTO record](01-record.md) · [예외 처리](../exception/03-handling.md) · [응답 형식](../api/01-response.md)

## 핵심 규칙
1. 입력 DTO(요청 본문, 검색 조건)의 record 필드에 제약 어노테이션을 선언한다.
2. Controller 파라미터에 `@Valid`를 붙인다. 없으면 제약은 실행되지 않는다.
3. 타입에 맞는 어노테이션을 쓰고, 요청의 숫자 필드는 래퍼 타입(`Long`, `Integer`)으로 선언한다.
4. 중첩 객체와 컬렉션 원소에도 `@Valid`를 붙인다.
5. 모든 제약에 한국어 `message`를 적는다.
6. 필드 간 조건은 DTO의 `@AssertTrue` 메서드로 검증한다.
7. 값만으로 판단할 수 있는 것은 DTO에서, DB 조회가 필요한 것은 Service에서 검증한다.

`@Valid`는 검증을 **실행**(중첩 객체로 전파)하고, 검증 **조건**은 `@NotNull`, `@Size` 같은 제약 어노테이션이 정한다.

검증에 실패하면 [`GlobalExceptionHandler`](../exception/03-handling.md)가 400, `INVALID_INPUT`과 필드별 `details`로 응답한다. DTO나 Controller에서 따로 처리하지 않는다.

---

## 규칙 1. 입력 DTO에 제약을 선언한다

응답 DTO와 projection record에는 붙이지 않는다.

✅ 올바른 예
```java
// category/dto/CategoryCreateRequest.java
public record CategoryCreateRequest(
        @NotNull(message = "카테고리 유형을 선택해주세요.")
        CategoryType type,                            // category 패키지의 유형 enum(이름은 예시)

        @NotBlank(message = "카테고리 이름을 입력해주세요.")
        @Size(max = 20, message = "카테고리 이름은 {max}자 이하로 입력해주세요.")
        String name,

        @NotBlank(message = "색상을 선택해주세요.")
        @Pattern(regexp = "^#[0-9A-F]{6}$", message = "색상 형식이 올바르지 않습니다.")
        String color,                                 // #RRGGBB. 대문자로 바꾼 뒤 검사

        @NotNull(message = "아이콘을 선택해주세요.")
        CategoryIcon icon
) {
    public CategoryCreateRequest {
        name = name == null ? null : name.strip();    // 공백 제거 후 검사(규칙 3)
        color = color == null ? null : color.strip().toUpperCase(Locale.ROOT);    // 대문자 통일 후 검사
    }
}
```

```java
// budget/dto/BudgetSetRequest.java
public record BudgetSetRequest(
        @NotNull(message = "카테고리를 선택해주세요.")
        Long categoryId,

        @NotNull(message = "예산 금액을 입력해주세요.")
        @PositiveOrZero(message = "예산 금액은 0원 이상이어야 합니다.")
        Long limitAmount
) {
}
```

❌ 금지 예
```java
// ❌ Service에서 직접 검사: 검증이 흩어지고 필드별 details가 만들어지지 않는다
if (request.name() == null || request.name().length() > 20) {
    throw new ApplicationException(SystemExceptionCode.INVALID_INPUT);
}
```

```java
// ❌ compact constructor에서 직접 검사: 객체 생성 단계에서 실패해 필드별 details가 없다
public record CategoryCreateRequest(String name) {
    public CategoryCreateRequest {
        if (name.length() > 20) {
            throw new IllegalArgumentException("name");
        }
    }
}
```

## 규칙 2. Controller에서 @Valid로 실행한다

요청 본문(`@RequestBody`)과 검색 조건(`@ModelAttribute`) 모두에 적용한다.

✅ 올바른 예
```java
// transaction/controller/TransactionController.java
@PostMapping
@ResponseStatus(HttpStatus.CREATED)
public SuccessResponse<TransactionResponse> create(
        @AuthenticationPrincipal Long userId, @Valid @RequestBody TransactionCreateRequest request) {
    return SuccessResponse.of(transactionService.create(userId, request));
}

@GetMapping
public SuccessResponse<PageResponse<TransactionSummaryResponse>> search(
        @AuthenticationPrincipal Long userId,
        @Valid @ModelAttribute TransactionSearchCondition condition,
        Pageable pageable) {
    return SuccessResponse.of(transactionService.search(userId, condition, pageable));
}
```

❌ 금지 예
```java
// ❌ @Valid 누락: record에 선언한 제약이 하나도 실행되지 않는다
public SuccessResponse<TransactionResponse> create(
        @AuthenticationPrincipal Long userId, @RequestBody TransactionCreateRequest request) {
    // ...
}
```

## 규칙 3. 타입에 맞는 어노테이션을 쓴다

| 검증 내용 | 어노테이션 | `null`이면 |
|---|---|---|
| 값 필수 (모든 타입) | `@NotNull` | 실패 |
| 문자열 필수 (공백만 있는 값 거부) | `@NotBlank` | 실패 |
| 목록 필수 (1개 이상) | `@NotEmpty` | 실패 |
| 글자 수·원소 수 `min` 이상 `max` 이하 | `@Size(min, max)` | 통과 |
| 0 초과 / 0 이상 | `@Positive` / `@PositiveOrZero` | 통과 |
| 숫자 범위 | `@Min`, `@Max` | 통과 |
| 과거 또는 오늘 날짜 | `@PastOrPresent` | 통과 |
| 이메일 / 형식 | `@Email` / `@Pattern(regexp)` | 통과 |

- "통과"인 어노테이션은 `null`을 막지 않는다. 필수 값이면 `@NotNull`, `@NotBlank`, `@NotEmpty`를 함께 붙인다. 선택 값은 범위 제약만 붙인다.
- `@Size`는 앞뒤 공백도 글자 수에 포함한다. 계약이 "공백 제거 후 검사"인 문자열은 record의 compact constructor에서 `strip()`으로 앞뒤 공백을 지운다(규칙 1 예제). 제약 검증은 객체가 만들어진 뒤에 실행되므로 지운 값으로 검사된다. compact constructor에서는 값만 바꾸고 검사하지 않는다(규칙 1 금지 예).
- 요청의 숫자는 래퍼 타입으로 선언한다. 원시 타입은 `null`이 될 수 없어 `@NotNull`로 누락을 확인할 수 없다.
- Jackson 기본 설정은 정수 필드에 들어온 소수(`12.5`)를 정수로 바꿀 수 있고, 이 변환은 제약 검증보다 먼저 일어난다. 금액을 받는 프로젝트이므로 `spring.jackson.deserialization.accept-float-as-int: false`로 거부하고, 요청 테스트로 확인한다.

✅ 올바른 예
```java
// transaction/dto/TransactionCreateRequest.java
public record TransactionCreateRequest(
        @NotNull(message = "카테고리를 선택해주세요.")
        Long categoryId,

        @NotNull(message = "거래 유형을 선택해주세요.")
        TransactionType type,

        @NotNull(message = "금액을 입력해주세요.")
        @Positive(message = "금액은 0원보다 커야 합니다.")
        Long amount,                                  // 필수: @NotNull + 범위

        @NotNull(message = "거래일을 입력해주세요.")
        LocalDate transactionDate,

        @Size(max = 200, message = "메모는 {max}자 이하로 입력해주세요.")
        String memo                                   // 선택: 범위 제약만
) {
    // toEntity: 02-conversion.md
}
```

❌ 금지 예
```java
// ❌ 원시 타입: 값이 빠져도 @NotNull로 알 수 없다
@NotNull long amount
```

```java
// ❌ @Size만 붙임: name이 null이면 통과한다
@Size(max = 20) String name
```

```java
// ❌ 타입에 맞지 않는 어노테이션: 검증할 때 UnexpectedTypeException이 발생한다
@NotBlank Long amount
```

## 규칙 4. 중첩 객체와 컬렉션 원소에도 @Valid

`@Valid`가 없으면 안쪽 객체의 제약은 검사하지 않는다. 컬렉션은 원소 타입 앞에 붙인다. 복사 규칙은 [DTO record](01-record.md)를 따른다.

✅ 올바른 예
```java
// transaction/dto/TransactionBulkCreateRequest.java
public record TransactionBulkCreateRequest(
        @NotEmpty(message = "등록할 거래가 없습니다.")
        @Size(max = 1000, message = "한 번에 {max}건까지 등록할 수 있습니다.")
        List<@Valid @NotNull(message = "비어 있는 거래가 있습니다.") TransactionCreateRequest> items
) {
    public TransactionBulkCreateRequest {
        items = items == null ? null : List.copyOf(items);
    }
}
```

중첩 필드의 오류는 `items[0].amount`처럼 위치가 포함된 `field`로 전달된다.

❌ 금지 예
```java
// ❌ @Valid 누락: 목록 크기만 검사하고 각 거래의 금액·날짜는 검사하지 않는다
public record TransactionBulkCreateRequest(
        @NotEmpty List<TransactionCreateRequest> items
) {
}
```

## 규칙 5. 모든 제약에 한국어 message를 적는다

`message`는 `details[].reason`으로 FE에 전달된다. 생략하면 라이브러리 기본 문구가 나가며 언어가 실행 환경에 따라 달라진다.
[예외 코드의 message](../exception/02-exception-code.md)처럼 클래스명, 컬럼명, 정규식 같은 내부 정보를 넣지 않는다. 제한 값은 `{min}`, `{max}`, `{value}`로 참조한다.

✅ 올바른 예
```java
@Size(max = 20, message = "카테고리 이름은 {max}자 이하로 입력해주세요.")
String name
```

❌ 금지 예
```java
// ❌ message 생략: 기본 문구가 FE에 나간다
@Size(max = 20)
String name
```

```java
// ❌ 내부 정보 노출, 제한 값 중복 작성
@Size(max = 20, message = "category.name VARCHAR(20) 초과")
String name
```

## 규칙 6. 필드 간 조건은 @AssertTrue로

둘 이상의 필드를 함께 봐야 하는 조건에 쓴다. 메서드 이름은 `is`로 시작하고 상태를 바꾸지 않는다. 필드가 `null`인 경우는 `true`를 반환해 필수 여부 검사와 겹치지 않게 한다.

✅ 올바른 예
```java
// transaction/dto/TransactionSearchCondition.java
public record TransactionSearchCondition(
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        TransactionType type,
        Long categoryId,
        @Size(max = 50, message = "검색어는 {max}자 이하로 입력해주세요.") String keyword
) {
    @AssertTrue(message = "시작일은 종료일보다 늦을 수 없습니다.")
    public boolean isDateRangeValid() {
        return from == null || to == null || !from.isAfter(to);
    }
}
```

이 오류의 `field`는 메서드 이름에서 온 `dateRangeValid`다.

❌ 금지 예
```java
// ❌ is로 시작하지 않는 메서드: 검증 대상으로 인식되지 않는다
@AssertTrue
public boolean checkDateRange() {
    return !from.isAfter(to); // null 검사도 없다
}
```

## 규칙 7. DTO 검증과 Service 검증을 나눈다

| 검증 | 위치 | 실패 응답 |
|---|---|---|
| 필수 여부, 길이, 범위, 형식, 필드 간 조건 | DTO 제약 | 400 `INVALID_INPUT` + `details` |
| 존재 여부, 소유권, 중복, 한도 등 DB·상태 확인 | Service | 도메인 [예외 코드](../exception/02-exception-code.md) |

제약은 DTO에만 선언한다. Controller의 개별 파라미터(`@RequestParam`, `@PathVariable`)에 제약을 붙이면 다른 예외로 처리돼 `details`가 빠진다. 검증할 파라미터는 record로 묶는다. Controller 클래스에 `@Validated`도 붙이지 않는다.

쿼리 파라미터는 제약이 없는 enum·숫자·날짜 하나뿐이어도 record(`@ModelAttribute`)로 받는다. `@RequestParam`으로 받으면 타입 변환 실패가 400 `BAD_REQUEST`(details 없음)가 되어 계약(쿼리 파라미터 형식 오류 = 400 `INVALID_INPUT` + details)과 달라진다. 예: `GET /api/categories?type=SAVING` → `{ "code": "INVALID_INPUT", "details": [{ "field": "type", "reason": "형식이 올바르지 않습니다." }] }`.

✅ 올바른 예
```java
// transaction/service/TransactionService.java
// 카테고리 존재·소유와 유형 일치는 DB를 조회해야 알 수 있으므로 Service에서 검사한다
Category category = categoryRepository.findByIdAndUserId(request.categoryId(), userId)
        .orElseThrow(() -> new ApplicationException(CategoryExceptionCode.CATEGORY_NOT_FOUND));
if (category.getType() != request.type()) {
    throw new ApplicationException(TransactionExceptionCode.TRANSACTION_CATEGORY_TYPE_MISMATCH);
}
```

```java
// transaction/code/TransactionExceptionCode.java
TRANSACTION_CATEGORY_TYPE_MISMATCH(HttpStatus.BAD_REQUEST, "TRANSACTION_CATEGORY_TYPE_MISMATCH", "거래 유형과 카테고리 유형이 다릅니다.")
```

❌ 금지 예
```java
// ❌ DB를 조회하는 커스텀 제약: DTO 검증이 repository에 의존한다
public record TransactionCreateRequest(@ExistingCategory Long categoryId /* ... */) {
}
```

```java
// ❌ Controller 파라미터에 직접 제약
@Validated
@RestController
public class CategoryController {

    @GetMapping("/api/categories")
    public SuccessResponse<List<CategoryResponse>> search(@RequestParam @Size(max = 20) String keyword) {
        // ...
    }
}
```

## 테스트

제약을 추가하면 경계값(허용되는 값과 거부되는 값)을 테스트한다.

```java
private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

@ParameterizedTest
@CsvSource({"1, true", "20, true", "21, false"})
void categoryNameLength(int length, boolean valid) {
    CategoryCreateRequest request =
            new CategoryCreateRequest(CategoryType.EXPENSE, "가".repeat(length), "#6B7280", CategoryIcon.TAG);

    assertThat(validator.validate(request).isEmpty()).isEqualTo(valid);
}

@Test
void categoryNameIsCheckedAfterStrip() {
    // 앞뒤 공백 포함 22자, 제거 후 20자 → 허용
    CategoryCreateRequest request = new CategoryCreateRequest(
            CategoryType.EXPENSE, " " + "가".repeat(20) + " ", "#6B7280", CategoryIcon.TAG);

    assertThat(validator.validate(request)).isEmpty();
    assertThat(request.name()).isEqualTo("가".repeat(20));
}
```

`@Valid` 누락(규칙 2)은 이 테스트로 잡히지 않으므로, API 테스트에서 잘못된 요청이 400인지 확인한다.
