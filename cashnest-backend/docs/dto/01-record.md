# DTO record 규칙

> 예시의 필드는 설명용이며 API 명세를 확정하지 않는다. `import`와 규칙에 무관한 코드는 생략했다(`// ...`).

변환 메서드(`toEntity`, `from`)는 [객체 변환](02-conversion.md), 제약 어노테이션은 [입력 검증](03-validation.md)에서 다룬다.

## 핵심 규칙
1. DTO는 모두 `record`이며 상태를 바꾸는 메서드를 두지 않는다.
2. 컬렉션은 compact constructor에서 `List.copyOf`로 복사한다. 배열 필드는 쓰지 않는다.
3. QueryDSL projection의 기본은 `Projections.constructor`이고, 실행 테스트가 필수다.
4. `@QueryProjection`은 정해진 상황에서만 쓴다.
5. `Projections.bean`, `Projections.fields`는 쓰지 않는다.

---

## 규칙 1. DTO는 모두 record

요청, 응답, 검색 조건, projection 결과, 중첩 DTO에 모두 적용한다.

✅ 올바른 예
```java
// transaction/dto/TransactionCreateRequest.java
public record TransactionCreateRequest(
        @NotNull(message = "카테고리를 선택해주세요.") Long categoryId,
        @NotNull(message = "거래 유형을 선택해주세요.") TransactionType type,
        @NotNull(message = "금액을 입력해주세요.") @Positive(message = "금액은 0원보다 커야 합니다.") Long amount,
        @NotNull(message = "거래일을 입력해주세요.") LocalDate transactionDate,
        @Size(max = 200, message = "메모는 {max}자 이하로 입력해주세요.") String memo
) {
    // toEntity: 02-conversion.md
}
```

```java
// transaction/dto/TransactionSearchCondition.java  (값이 없는 조건은 null)
public record TransactionSearchCondition(
        // 쿼리 파라미터로 받는 날짜는 ISO 형식(2026-11-30)을 명시한다
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        TransactionType type,
        Long categoryId,
        @Size(max = 50, message = "검색어는 {max}자 이하로 입력해주세요.") String keyword
) {
    // 필드 간 검증(from <= to): 03-validation.md
}
```

```java
// transaction/dto/TransactionResponse.java
public record TransactionResponse(
        Long id,
        TransactionType type,
        long amount,
        LocalDate transactionDate,
        String categoryName,
        String memo
) {
    // from: 02-conversion.md
}
```

❌ 금지 예
```java
// ❌ 가변 클래스 DTO
@Getter
@Setter
public class TransactionCreateRequest {
    private Long categoryId;
    private Long amount;
}
```

## 규칙 2. 컬렉션은 복사해서 보관한다

`record`는 필드 재할당만 막는다. 컬렉션 내용까지 막으려면 복사해야 한다.
요청 DTO는 목록이 `null`이면 그대로 둔다. 바로 `List.copyOf(null)`을 호출하면 Bean Validation이 검사하기 전에 `NullPointerException`이 난다.
`List.copyOf`는 `null` 원소도 허용하지 않는다. `[null]` 같은 요청은 객체 생성 단계에서 실패하며, 400으로 응답되는지 테스트로 확인한다.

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

❌ 금지 예
```java
// ❌ 복사하지 않음: 원본 리스트를 바꾸면 DTO도 바뀐다
public record TransactionBulkCreateRequest(List<TransactionCreateRequest> items) {
}
```

```java
// ❌ 배열 필드: 원소를 언제든 바꿀 수 있고 equals도 내용을 비교하지 않는다
public record ReceiptUploadRequest(byte[] image) {
}
```

## 규칙 3. projection의 기본은 Projections.constructor

조회 결과는 Entity를 거치지 않고 record로 바로 받을 수 있다.
인자의 순서·타입이 record 생성자와 달라도 **컴파일에서는 잡히지 않는다.** 이 방식을 쓰는 쿼리는 실제 DB(Testcontainers)에서 실행하고 값을 확인하는 테스트가 필수다.

✅ 올바른 예
```java
// transaction/dto/TransactionSummaryResponse.java
public record TransactionSummaryResponse(
        Long id,
        String categoryName,
        long amount,
        LocalDate transactionDate
) {
}
```

```java
// transaction/repository/TransactionQueryRepositoryImpl.java
.select(Projections.constructor(TransactionSummaryResponse.class,
        transaction.id,                 // record 선언 순서와 같게
        category.name,
        transaction.amount,
        transaction.transactionDate))
```

```java
// 테스트: 쿼리를 실행해 필드별 값을 확인한다
assertThat(result.getContent())
        .extracting(TransactionSummaryResponse::categoryName, TransactionSummaryResponse::amount)
        .containsExactly(tuple("식비", 12_000L));
```

❌ 금지 예
```java
// ❌ record 선언과 순서가 다름: 컴파일은 되지만 실행할 때 실패한다
.select(Projections.constructor(TransactionSummaryResponse.class,
        category.name,
        transaction.id,
        transaction.amount,
        transaction.transactionDate))
```

## 규칙 4. @QueryProjection은 정해진 상황에서만

코드 생성·빌드 비용이 늘 수 있고 DTO가 QueryDSL에 의존하게 되므로 모든 projection에 붙이지 않는다. 아래 중 하나에 해당하면 쓴다.

| 상황 | 판단 기준 |
|---|---|
| 복잡한 쿼리 | 집계·`groupBy`, 서브쿼리, 조인 2개 이상 중 하나 |
| 결과 타입 매칭의 안정성이 필요 | 생성자 인자 5개 이상, 또는 금액처럼 틀리면 영향이 큰 계산 결과를 담음 |

그 외에는 규칙 3을 따른다. 인자의 타입·개수 오류는 컴파일에서 잡힌다. 다만 **같은 타입끼리 순서가 바뀐 오류는 두 방식 모두 잡지 못하므로** 값을 확인하는 테스트는 여전히 필요하다.

✅ 올바른 예 (집계 + 금액 계산 결과)
```java
// transaction/dto/CategorySpendingResponse.java
public record CategorySpendingResponse(
        Long categoryId,
        String categoryName,
        long totalAmount
) {
    @QueryProjection
    public CategorySpendingResponse {
    }
}
```

```java
// transaction/repository/TransactionQueryRepositoryImpl.java
// 설명용 집계 예시. STAT-02의 실제 기준(커스텀은 상위 기본 카테고리로 합산, 저축 카테고리 제외)은 docs/project/03-api-contract.md §5를 따른다
@Override
public List<CategorySpendingResponse> sumExpenseByCategory(Long userId, LocalDate from, LocalDate to) {
    return queryFactory
            .select(new QCategorySpendingResponse(
                    category.id,
                    category.name,
                    transaction.amount.sum()))
            .from(transaction)
            .join(transaction.category, category)
            .where(
                    transaction.userId.eq(userId),
                    transaction.type.eq(TransactionType.EXPENSE),
                    transaction.transactionDate.between(from, to))
            .groupBy(category.id, category.name)
            .orderBy(transaction.amount.sum().desc())
            .fetch();
}
```

❌ 금지 예
```java
// ❌ 조인 없는 단순 조회에 @QueryProjection: Projections.constructor를 쓴다
public record CategoryNameResponse(Long id, String name) {
    @QueryProjection
    public CategoryNameResponse {
    }
}
```

## 규칙 5. Projections.bean, fields는 쓰지 않는다

두 방식은 빈 객체를 만든 뒤 setter나 필드로 값을 넣는다. record의 불변 구조와 맞지 않는다.

✅ 올바른 예
```java
Projections.constructor(TransactionSummaryResponse.class,
        transaction.id, category.name, transaction.amount, transaction.transactionDate)
```

❌ 금지 예
```java
// ❌ setter 기반
Projections.bean(TransactionSummaryResponse.class, transaction.id, transaction.amount)
```

```java
// ❌ 필드 직접 주입
Projections.fields(TransactionSummaryResponse.class, transaction.id, transaction.amount)
```
