# 객체 변환 규칙 (DTO ↔ Entity)

> 예시의 필드는 설명용이다. `import`와 규칙에 무관한 코드는 생략했다(`// ...`).

관련 문서: [DTO record](01-record.md) · [Entity](../persistence/02-entity.md)

## 핵심 규칙
1. 객체를 받아 완성된 객체를 반환한다. `new` 후 `setX()`를 나열하지 않는다.
2. 요청 → Entity: 요청 record의 `toEntity(...)`, 수정은 `toUpdate(...)`.
3. Entity → 응답: 응답 record의 `static from(entity)`.
4. 변환은 Service의 트랜잭션 안에서 한다. Controller는 Entity를 받거나 반환하지 않는다.

별도 Mapper 클래스는 두지 않는다. Entity는 DTO를 모른다.

---

## 규칙 1. 객체를 받아 객체를 반환한다

✅ 올바른 예
```java
Transaction saved = transactionRepository.save(request.toEntity(userId, category));
return TransactionResponse.from(saved);
```

❌ 금지 예
```java
// ❌ 빈 객체를 만들고 값을 하나씩 설정: 누락해도 컴파일되고, 객체가 중간 상태를 가진다
TransactionResponse response = new TransactionResponse();
response.setId(saved.getId());
response.setAmount(saved.getAmount());
response.setMemo(saved.getMemo());
return response;
```

## 규칙 2. 요청 record가 toEntity / toUpdate를 가진다

연관 Entity(`category`)는 Service가 조회해 인자로 넘긴다. DTO는 repository를 호출하지 않는다. `userId`는 요청 필드가 아니라 인증 정보에서 받아 넘긴다.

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
    public Transaction toEntity(Long userId, Category category) {
        return Transaction.create(userId, category, type, amount, transactionDate, memo);
    }
}
```

```java
// transaction/dto/TransactionUpdateRequest.java
public record TransactionUpdateRequest(
        @NotNull(message = "카테고리를 선택해주세요.") Long categoryId,
        @NotNull(message = "거래 유형을 선택해주세요.") TransactionType type,
        @NotNull(message = "금액을 입력해주세요.") @Positive(message = "금액은 0원보다 커야 합니다.") Long amount,
        @NotNull(message = "거래일을 입력해주세요.") LocalDate transactionDate,
        @Size(max = 200, message = "메모는 {max}자 이하로 입력해주세요.") String memo
) {
    public TransactionUpdate toUpdate(Category category) {
        return new TransactionUpdate(category, type, amount, transactionDate, memo);
    }
}
```

❌ 금지 예
```java
// ❌ 요청에서 userId를 받음: 다른 사용자의 id를 넣을 수 있다
public record TransactionCreateRequest(Long userId, Long categoryId, Long amount) {
}
```

```java
// ❌ DTO가 repository를 호출
public Transaction toEntity(CategoryRepository categoryRepository) {
    Category category = categoryRepository.findById(categoryId).orElseThrow();
    // ...
}
```

## 규칙 3. 응답 record가 static from을 가진다

목록은 stream으로 변환한다.

✅ 올바른 예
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
    public static TransactionResponse from(Transaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getType(),
                transaction.getAmount(),
                transaction.getTransactionDate(),
                transaction.getCategory().getName(),
                transaction.getMemo());
    }
}
```

```java
List<TransactionResponse> responses = transactions.stream()
        .map(TransactionResponse::from)
        .toList();
```

❌ 금지 예
```java
// ❌ Entity가 DTO를 만듦: Entity가 API 형식에 의존한다
public class Transaction {
    public TransactionResponse toDto() {
        // ...
    }
}
```

projection으로 조회한 record는 이미 DTO이므로 `from`이 필요 없다([projection](01-record.md)).

## 규칙 4. 변환은 Service의 트랜잭션 안에서

`from`이 `LAZY` 연관관계(`category`)를 읽으므로 트랜잭션 밖에서 변환하면 안 된다. 목록을 변환할 때는 [fetch join](../persistence/01-repository.md)으로 조회해 N+1 쿼리를 피한다. `spring.jpa.open-in-view`는 `false`다(`application.yml`). 트랜잭션이 끝난 뒤(Controller, 응답 직렬화)에 LAZY 연관관계를 읽으면 `LazyInitializationException`이 난다.

✅ 올바른 예 (Service 전체 흐름)
```java
// transaction/service/TransactionService.java
@Service
@Transactional(readOnly = true)
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final TransactionQueryRepository transactionQueryRepository;
    private final CategoryRepository categoryRepository;

    // 생성자 ...

    public TransactionResponse get(Long userId, Long transactionId) {
        return transactionQueryRepository.findDetail(transactionId, userId)
                .map(TransactionResponse::from)
                .orElseThrow(() -> new ApplicationException(TransactionExceptionCode.TRANSACTION_NOT_FOUND));
    }

    @Transactional
    public TransactionResponse create(Long userId, TransactionCreateRequest request) {
        Category category = findCategory(userId, request.categoryId());
        Transaction saved = transactionRepository.save(request.toEntity(userId, category));
        return TransactionResponse.from(saved);
    }

    @Transactional
    public TransactionResponse update(Long userId, Long transactionId, TransactionUpdateRequest request) {
        Transaction target = transactionRepository.findByIdAndUserId(transactionId, userId)
                .orElseThrow(() -> new ApplicationException(TransactionExceptionCode.TRANSACTION_NOT_FOUND));
        target.update(request.toUpdate(findCategory(userId, request.categoryId())));
        return TransactionResponse.from(target);
    }

    // search, delete: 01-repository.md

    private Category findCategory(Long userId, Long categoryId) {
        return categoryRepository.findByIdAndUserId(categoryId, userId)
                .orElseThrow(() -> new ApplicationException(CategoryExceptionCode.CATEGORY_NOT_FOUND));
    }
}
```

❌ 금지 예
```java
// ❌ Controller가 Entity를 받아 변환: 트랜잭션 밖이라 LAZY 로딩이 실패할 수 있다
@GetMapping("/{id}")
public SuccessResponse<TransactionResponse> get(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
    Transaction entity = transactionService.getEntity(userId, id);
    return SuccessResponse.of(TransactionResponse.from(entity));
}
```

```java
// ❌ Entity를 그대로 반환
@GetMapping("/{id}")
public Transaction get(@PathVariable Long id) {
    // ...
}
```
