# Entity 규칙

> 예시의 필드는 설명용이며 ERD를 확정하지 않는다. `import`와 규칙에 무관한 코드는 생략했다(`// ...`).

Entity는 JPA 특성상 불변 객체로 만들 수 없다. 대신 **상태를 바꾸는 경로를 제한**한다. DTO의 불변성은 [DTO record](../dto/01-record.md)를 따른다.

## 핵심 규칙
1. public setter를 두지 않는다(`@Setter`, `@Data` 포함). 기본 생성자는 `protected`다.
2. 생성은 정적 팩토리로 한다.
3. 수정은 의도가 드러나는 메서드에 객체를 넘긴다. Entity는 DTO를 모른다.
4. 컬렉션 getter는 수정할 수 없는 뷰를 반환한다.
5. 연관관계는 `LAZY`다.

---

## 규칙 1. setter 없이, 기본 생성자는 protected

✅ 올바른 예
```java
// transaction/domain/Transaction.java
@Entity
public class Transaction extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransactionType type;

    @Column(nullable = false)
    private long amount;

    @Column(nullable = false)
    private LocalDate transactionDate;

    private String memo;

    protected Transaction() {
    }

    // 생성자, 정적 팩토리(규칙 2), 수정 메서드(규칙 3)

    public Long getId() {
        return id;
    }

    // 나머지 getter ...
}
```

❌ 금지 예
```java
// ❌ @Setter, @Data: 어디서든 상태를 바꿀 수 있어 변경 지점을 추적할 수 없다
@Entity
@Data
public class Transaction {
    // ...
}
```

```java
// ❌ 직접 작성한 public setter도 같다
public void setAmount(long amount) {
    this.amount = amount;
}
```

## 규칙 2. 생성은 정적 팩토리로

완성된 상태로 생성한다. 팩토리 안에서도 setter를 나열하지 않는다. 요청 DTO에서 만드는 방법은 [객체 변환](../dto/02-conversion.md)을 따른다.

✅ 올바른 예
```java
// transaction/domain/Transaction.java
private Transaction(Long userId, Category category, TransactionType type,
                    long amount, LocalDate transactionDate, String memo) {
    this.userId = userId;
    this.category = category;
    this.type = type;
    this.amount = amount;
    this.transactionDate = transactionDate;
    this.memo = memo;
}

public static Transaction create(Long userId, Category category, TransactionType type,
                                 long amount, LocalDate transactionDate, String memo) {
    return new Transaction(userId, category, type, amount, transactionDate, memo);
}
```

❌ 금지 예
```java
// ❌ 빈 객체를 만든 뒤 값을 채움: 필수 값이 빠진 객체가 존재할 수 있다
Transaction entity = new Transaction();
entity.setUserId(userId);
entity.setAmount(amount);
```

## 규칙 3. 수정은 의도가 드러나는 메서드에 객체를 넘긴다

수정할 값은 `domain/`의 record에 담는다. Entity가 요청 DTO를 직접 받지 않으므로 API 형식이 바뀌어도 Entity는 영향을 받지 않는다. 저장은 dirty checking에 맡긴다.

✅ 올바른 예
```java
// transaction/domain/TransactionUpdate.java
public record TransactionUpdate(
        Category category,
        TransactionType type,
        long amount,
        LocalDate transactionDate,
        String memo
) {
}
```

```java
// transaction/domain/Transaction.java
public void update(TransactionUpdate changes) {
    this.category = changes.category();
    this.type = changes.type();
    this.amount = changes.amount();
    this.transactionDate = changes.transactionDate();
    this.memo = changes.memo();
}
```

```java
// transaction/service/TransactionService.java  (@Transactional 메서드 안)
target.update(request.toUpdate(category)); // save() 호출 없이 dirty checking으로 반영
```

❌ 금지 예
```java
// ❌ Service에서 값을 하나씩 설정: 어떤 변경인지 드러나지 않는다
target.setCategory(category);
target.setAmount(request.amount());
target.setMemo(request.memo());
```

```java
// ❌ Entity가 요청 DTO에 의존
public void update(TransactionUpdateRequest request) {
    this.amount = request.amount();
}
```

## 규칙 4. 컬렉션은 수정할 수 없는 뷰로 반환한다

컬렉션 변경은 Entity의 메서드로 한다. 예: `Transaction.replaceTags(List<Tag>)`([데이터 모델 §5 태그](../../../docs/project/04-data-model.md)).

✅ 올바른 예
```java
// transaction/domain/Transaction.java
@OneToMany(mappedBy = "transaction", cascade = CascadeType.ALL, orphanRemoval = true)
private List<TransactionTag> transactionTags = new ArrayList<>();

public List<TransactionTag> getTransactionTags() {
    return Collections.unmodifiableList(transactionTags);
}
```

❌ 금지 예
```java
// ❌ 내부 리스트를 그대로 반환: 밖에서 add/remove할 수 있다
public List<TransactionTag> getTransactionTags() {
    return transactionTags;
}
```

## 규칙 5. 연관관계는 LAZY

함께 필요한 연관 데이터는 [QueryDSL fetch join](01-repository.md)으로 조회한다.

✅ 올바른 예
```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "category_id")
private Category category;
```

❌ 금지 예
```java
// ❌ @ManyToOne의 기본값은 EAGER다. fetch를 생략하지 않는다
@ManyToOne
private Category category;
```
