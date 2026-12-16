# Repository 규칙 (JPA / QueryDSL)

> 예시의 필드는 설명용이며 ERD를 확정하지 않는다. `import`와 규칙에 무관한 코드는 생략했다(`// ...`).
> `transaction`, `category`는 `QTransaction.transaction`, `QCategory.category`를 static import한 것이다.

## 핵심 규칙
1. Spring Data 제공 함수와 QueryDSL 쿼리는 interface를 나눠 각각의 파일에 둔다.
2. 두 interface는 서로 상속하지 않고, Service에 각각 주입한다.
3. 직접 작성하는 쿼리는 QueryDSL로 쓴다. `@Query`, 문자열 JPQL, native query는 쓰지 않는다.
4. 파생 쿼리 메서드는 고정 조건 2개 이하의 단순 조회에만 쓴다.
5. 검색 조건은 record 객체로 전달하고, 동적 조건은 `BooleanExpression`으로 조합한다.
6. 사용자 데이터 접근에는 `userId` 조건이 필수다.
7. 정렬 필드는 허용 목록으로 매핑한다.
8. 벌크 연산 전후로 영속성 컨텍스트를 flush/clear한다.

---

## 규칙 1. 파일 3개로 나눈다

도메인의 `repository/`에 둔다.

| 파일 | 역할 |
|---|---|
| `TransactionRepository` | `extends JpaRepository`. 제공 함수(`save`, `delete` 등)와 파생 쿼리 |
| `TransactionQueryRepository` | QueryDSL 쿼리를 선언하는 interface. **아무것도 상속하지 않는다** |
| `TransactionQueryRepositoryImpl` | `@Repository`. `JPAQueryFactory`로 구현 |

✅ 올바른 예
```java
// transaction/repository/TransactionRepository.java
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    Optional<Transaction> findByIdAndUserId(Long id, Long userId);
}
```

```java
// transaction/repository/TransactionQueryRepository.java
public interface TransactionQueryRepository {

    Optional<Transaction> findDetail(Long id, Long userId);

    Page<TransactionSummaryResponse> search(Long userId, TransactionSearchCondition condition, Pageable pageable);

    List<CategorySpendingResponse> sumExpenseByCategory(Long userId, LocalDate from, LocalDate to);

    long changeCategory(Long userId, Long fromCategoryId, Category toCategory);
}
```

```java
// transaction/repository/TransactionQueryRepositoryImpl.java
@Repository
public class TransactionQueryRepositoryImpl implements TransactionQueryRepository {

    private final JPAQueryFactory queryFactory;
    private final EntityManager entityManager;

    public TransactionQueryRepositoryImpl(JPAQueryFactory queryFactory, EntityManager entityManager) {
        this.queryFactory = queryFactory;
        this.entityManager = entityManager;
    }

    @Override
    public Optional<Transaction> findDetail(Long id, Long userId) {
        return Optional.ofNullable(queryFactory
                .selectFrom(transaction)
                .join(transaction.category, category).fetchJoin()
                .where(transaction.id.eq(id), transaction.userId.eq(userId))
                .fetchOne());
    }

    // search: 규칙 5, sumExpenseByCategory: dto/01-record.md, changeCategory: 규칙 8
}
```

```java
// global/config/QuerydslConfig.java
@Configuration
public class QuerydslConfig {

    @Bean
    public JPAQueryFactory jpaQueryFactory(EntityManager entityManager) {
        return new JPAQueryFactory(entityManager);
    }
}
```

❌ 금지 예
```java
// ❌ QueryDSL 구현을 JpaRepository 파일에 default 메서드로 섞음: 두 방식이 한 파일에 모인다
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    default List<Transaction> search(JPAQueryFactory queryFactory, Long userId) {
        // ...
    }
}
```

## 규칙 2. 상속으로 합치지 않고 각각 주입한다

호출하는 코드만 보고 JPA 제공 함수인지 QueryDSL인지 구별할 수 있어야 한다.

✅ 올바른 예
```java
// transaction/service/TransactionService.java
@Service
@Transactional(readOnly = true)
public class TransactionService {

    private final TransactionRepository transactionRepository;           // JPA 제공 함수
    private final TransactionQueryRepository transactionQueryRepository; // QueryDSL

    // 생성자 ...

    public PageResponse<TransactionSummaryResponse> search(
            Long userId, TransactionSearchCondition condition, Pageable pageable) {
        return PageResponse.from(transactionQueryRepository.search(userId, condition, pageable));
    }

    @Transactional
    public void delete(Long userId, Long transactionId) {
        Transaction target = transactionRepository.findByIdAndUserId(transactionId, userId)
                .orElseThrow(() -> new ApplicationException(TransactionExceptionCode.TRANSACTION_NOT_FOUND));
        transactionRepository.delete(target);
    }
}
```

❌ 금지 예
```java
// ❌ JpaRepository가 QueryDSL interface를 상속: 호출부에서 둘이 구별되지 않는다
public interface TransactionRepository
        extends JpaRepository<Transaction, Long>, TransactionQueryRepository {
}
```

```java
// ❌ QueryDSL interface가 JpaRepository를 상속: 제공 함수가 섞인다
public interface TransactionQueryRepository extends JpaRepository<Transaction, Long> {
}
```

## 규칙 3. 직접 작성하는 쿼리는 QueryDSL로 쓴다

native query가 꼭 필요하면(QueryDSL로 표현할 수 없는 경우) CTO 승인을 받는다.

✅ 올바른 예
```java
// transaction/repository/TransactionQueryRepositoryImpl.java
@Override
public Optional<Transaction> findDetail(Long id, Long userId) {
    return Optional.ofNullable(queryFactory
            .selectFrom(transaction)
            .join(transaction.category, category).fetchJoin()
            .where(transaction.id.eq(id), transaction.userId.eq(userId))
            .fetchOne());
}
```

❌ 금지 예
```java
// ❌ @Query JPQL: 문자열 쿼리는 컴파일에서 타입이 검증되지 않는다
@Query("select t from Transaction t join fetch t.category where t.id = :id and t.userId = :userId")
Optional<Transaction> findDetail(@Param("id") Long id, @Param("userId") Long userId);
```

```java
// ❌ 문자열 JPQL
entityManager.createQuery("select t from Transaction t where t.userId = :userId", Transaction.class);
```

```java
// ❌ 승인 없는 native query
@Query(value = "SELECT * FROM transaction WHERE user_id = :userId", nativeQuery = true)
List<Transaction> findAllNative(@Param("userId") Long userId);
```

## 규칙 4. 파생 쿼리 메서드는 단순 조회에만 쓴다

| 상황 | 사용 |
|---|---|
| 고정 조건 2개 이하의 단순 조회·존재 확인 | 파생 쿼리 (`TransactionRepository`) |
| 조건 3개 이상, 동적 조건, 조인, fetch join, 집계, DTO 조회, 벌크 연산 | QueryDSL (`TransactionQueryRepository`) |

✅ 올바른 예
```java
// transaction/repository/TransactionRepository.java
Optional<Transaction> findByIdAndUserId(Long id, Long userId);

boolean existsByUserIdAndCategoryId(Long userId, Long categoryId);
```

❌ 금지 예
```java
// ❌ 조건 4개와 정렬을 메서드 이름에 담음: QueryDSL로 작성한다
List<Transaction> findByUserIdAndTypeAndCategoryIdAndTransactionDateBetweenOrderByAmountDesc(
        Long userId, TransactionType type, Long categoryId, LocalDate from, LocalDate to);
```

## 규칙 5. 검색 조건은 객체로, 동적 조건은 BooleanExpression으로

조건 메서드는 값이 없으면 `null`을 반환한다. `where(...)`는 `null`을 무시한다.
`TransactionSearchCondition`의 정의는 [DTO record](../dto/01-record.md)를 따른다.

✅ 올바른 예
```java
// transaction/repository/TransactionQueryRepositoryImpl.java
@Override
public Page<TransactionSummaryResponse> search(
        Long userId, TransactionSearchCondition condition, Pageable pageable) {
    BooleanExpression[] predicates = {
            transaction.userId.eq(userId),
            dateFrom(condition.from()),
            dateTo(condition.to()),
            typeEq(condition.type()),
            categoryIdEq(condition.categoryId()),
            memoContains(condition.keyword())
    };

    List<TransactionSummaryResponse> content = queryFactory
            .select(Projections.constructor(TransactionSummaryResponse.class,
                    transaction.id,
                    category.name,
                    transaction.amount,
                    transaction.transactionDate))
            .from(transaction)
            .join(transaction.category, category)
            .where(predicates)
            .orderBy(orders(pageable.getSort()))
            .offset(pageable.getOffset())
            .limit(pageable.getPageSize())
            .fetch();

    JPAQuery<Long> countQuery = queryFactory
            .select(transaction.count())
            .from(transaction)
            .where(predicates);

    return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
}

private BooleanExpression dateFrom(LocalDate from) {
    return from == null ? null : transaction.transactionDate.goe(from);
}

private BooleanExpression dateTo(LocalDate to) {
    return to == null ? null : transaction.transactionDate.loe(to);
}

private BooleanExpression typeEq(TransactionType type) {
    return type == null ? null : transaction.type.eq(type);
}

private BooleanExpression categoryIdEq(Long categoryId) {
    return categoryId == null ? null : transaction.category.id.eq(categoryId);
}

private BooleanExpression memoContains(String keyword) {
    return keyword == null || keyword.isBlank() ? null : transaction.memo.containsIgnoreCase(keyword);
}
```

❌ 금지 예
```java
// ❌ 파라미터 나열: 순서가 바뀌기 쉽고, 조건이 늘 때마다 시그니처가 바뀐다
Page<TransactionSummaryResponse> search(
        Long userId, LocalDate from, LocalDate to, TransactionType type,
        Long categoryId, String keyword, Pageable pageable);
```

```java
// ❌ Map 전달: 어떤 조건이 있는지 타입으로 알 수 없다
Page<TransactionSummaryResponse> search(Map<String, Object> params, Pageable pageable);
```

## 규칙 6. 사용자 데이터는 userId 조건으로 접근한다

조회, 수정, 삭제, 벌크 연산 모두에 적용한다. `userId`는 요청 본문이나 파라미터가 아니라 인증 정보에서 가져온다.

✅ 올바른 예
```java
// transaction/service/TransactionService.java
Transaction target = transactionRepository.findByIdAndUserId(transactionId, userId)
        .orElseThrow(() -> new ApplicationException(TransactionExceptionCode.TRANSACTION_NOT_FOUND));
```

❌ 금지 예
```java
// ❌ findById 단독 사용: id만 알면 다른 사용자의 거래에 접근할 수 있다
Transaction target = transactionRepository.findById(transactionId)
        .orElseThrow(() -> new ApplicationException(TransactionExceptionCode.TRANSACTION_NOT_FOUND));
```

## 규칙 7. 정렬 필드는 허용 목록으로 매핑한다

✅ 올바른 예
```java
// transaction/repository/TransactionQueryRepositoryImpl.java
private static final Map<String, ComparableExpressionBase<?>> SORTABLE = Map.of(
        "transactionDate", transaction.transactionDate,
        "amount", transaction.amount);

private OrderSpecifier<?>[] orders(Sort sort) {
    List<OrderSpecifier<?>> orders = new ArrayList<>();
    for (Sort.Order order : sort) {
        ComparableExpressionBase<?> path = SORTABLE.get(order.getProperty());
        if (path == null) {
            throw new ApplicationException(SystemExceptionCode.INVALID_INPUT);
        }
        orders.add(order.isAscending() ? path.asc() : path.desc());
    }
    if (orders.isEmpty()) {
        orders.add(transaction.transactionDate.desc());
    }
    orders.add(transaction.id.desc()); // 페이징 순서를 고정한다
    return orders.toArray(OrderSpecifier<?>[]::new);
}
```

❌ 금지 예
```java
// ❌ 사용자 입력으로 정렬 경로를 만듦: 쿼리 주입 위험이 있다
PathBuilder<Transaction> path = new PathBuilder<>(Transaction.class, "transaction");
for (Sort.Order order : sort) {
    query.orderBy(new OrderSpecifier<>(Order.ASC, path.getString(order.getProperty())));
}
```

## 규칙 8. 벌크 연산 전후로 flush/clear한다

벌크 연산은 영속성 컨텍스트를 거치지 않고 DB를 바로 바꾼다. 실행 전에 `flush`로 대기 중인 변경을 반영하고, 실행 후에 `clear`로 이전 상태의 Entity를 비운다.
dirty checking과 JPA Auditing이 동작하지 않으므로 수정 시각 같은 값은 필요하면 직접 `set`한다. 이 `set`은 쿼리의 SET 절이며 [Entity setter](02-entity.md)와 다르다. 호출하는 Service 메서드에는 `@Transactional`이 필요하다.

✅ 올바른 예
```java
// transaction/repository/TransactionQueryRepositoryImpl.java
@Override
public long changeCategory(Long userId, Long fromCategoryId, Category toCategory) {
    entityManager.flush();
    long updated = queryFactory
            .update(transaction)
            .set(transaction.category, toCategory)
            .set(transaction.updatedAt, Instant.now(clock))
            .where(transaction.userId.eq(userId), transaction.category.id.eq(fromCategoryId))
            .execute();
    entityManager.clear();
    return updated;
}
```
- 거래를 다른 카테고리로 옮기는 벌크 UPDATE는 updated_at을 함께 바꾼다([데이터 모델 §4 삭제](../../../docs/project/04-data-model.md)).

❌ 금지 예
```java
// ❌ clear가 없음: 이미 조회한 Entity에는 이전 카테고리가 남는다. userId 조건도 없다
return queryFactory
        .update(transaction)
        .set(transaction.category, toCategory)
        .where(transaction.category.id.eq(fromCategoryId))
        .execute();
```
