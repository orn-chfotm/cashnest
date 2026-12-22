# Entity 규칙

> 예시의 필드는 설명용이며 ERD를 확정하지 않는다. `import`와 규칙에 무관한 코드는 생략했다(`// ...`).

Entity는 JPA 특성상 불변 객체로 만들 수 없다. 대신 **상태를 바꾸는 경로를 제한**한다. DTO의 불변성은 [DTO record](../dto/01-record.md)를 따른다.

## 핵심 규칙
1. public setter를 두지 않는다(`@Setter`, `@Data` 포함). 기본 생성자는 `protected`이며 `@NoArgsConstructor(access = AccessLevel.PROTECTED)`로 만든다. Entity에 쓰는 Lombok은 이것뿐이다([생성자 주입](../injection/01-constructor.md) 규칙 5·6).
2. 생성은 정적 팩토리로 한다.
3. 수정은 의도가 드러나는 메서드에 객체를 넘긴다. Entity는 DTO를 모른다.
4. 컬렉션 getter는 수정할 수 없는 뷰를 반환한다.
5. 연관관계는 `LAZY`다.

---

## 규칙 1. setter 없이, 기본 생성자는 protected

✅ 올바른 예
```java
// ledger/domain/Ledger.java
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA(Hibernate)가 쓰는 기본 생성자. 밖에서 new Ledger()로 만들 수 없다
public class Ledger extends BaseTimeEntity {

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
    private CategoryType type;

    @Column(nullable = false)
    private long amount;

    @Column(nullable = false)
    private LocalDate ledgerDate;

    private String memo;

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
public class Ledger {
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
// ledger/domain/Ledger.java
private Ledger(Long userId, Category category, CategoryType type,
                    long amount, LocalDate ledgerDate, String memo) {
    this.userId = userId;
    this.category = category;
    this.type = type;
    this.amount = amount;
    this.ledgerDate = ledgerDate;
    this.memo = memo;
}

public static Ledger create(Long userId, Category category, CategoryType type,
                                 long amount, LocalDate ledgerDate, String memo) {
    return new Ledger(userId, category, type, amount, ledgerDate, memo);
}
```

❌ 금지 예
```java
// ❌ 빈 객체를 만든 뒤 값을 채움: 필수 값이 빠진 객체가 존재할 수 있다
Ledger entity = new Ledger();
entity.setUserId(userId);
entity.setAmount(amount);
```

## 규칙 3. 수정은 의도가 드러나는 메서드에 객체를 넘긴다

수정할 값은 `domain/`의 record에 담는다. Entity가 요청 DTO를 직접 받지 않으므로 API 형식이 바뀌어도 Entity는 영향을 받지 않는다. 저장은 dirty checking에 맡긴다.

✅ 올바른 예
```java
// ledger/domain/LedgerUpdate.java
public record LedgerUpdate(
        Category category,
        CategoryType type,
        long amount,
        LocalDate ledgerDate,
        String memo
) {
}
```

```java
// ledger/domain/Ledger.java
public void update(LedgerUpdate changes) {
    this.category = changes.category();
    this.type = changes.type();
    this.amount = changes.amount();
    this.ledgerDate = changes.ledgerDate();
    this.memo = changes.memo();
}
```

```java
// ledger/service/LedgerService.java  (@Transactional 메서드 안)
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
public void update(LedgerUpdateRequest request) {
    this.amount = request.amount();
}
```

## 규칙 4. 컬렉션은 수정할 수 없는 뷰로 반환한다

컬렉션 변경은 Entity의 메서드로 한다. 예: `Ledger.replaceTags(List<Tag>)`([데이터 모델 §5 태그](../../../docs/project/04-data-model.md)).

✅ 올바른 예
```java
// ledger/domain/Ledger.java
@OneToMany(mappedBy = "ledger", cascade = CascadeType.ALL, orphanRemoval = true)
private List<LedgerTag> ledgerTags = new ArrayList<>();

public List<LedgerTag> getLedgerTags() {
    return Collections.unmodifiableList(ledgerTags);
}
```

❌ 금지 예
```java
// ❌ 내부 리스트를 그대로 반환: 밖에서 add/remove할 수 있다
public List<LedgerTag> getLedgerTags() {
    return ledgerTags;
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
