# category PA1 (BE) 리뷰 (2026-12-16)

- task: category / design: none
- 대상: `develop-category-PA1` f99a5eb(test) → cff382e(구현), 기준 2bf4ed8. `git diff 2bf4ed8 cff382e`
- 실행 증거: 재사용(PA: cff382e에서 `build` 종료 코드 0, 243 tests, failures 0, errors 0. PL: `git diff f99a5eb cff382e -- cashnest-backend/src/test` 0줄, red 92건). 지시에 따라 Gradle·테스트는 실행하지 않았다. 추가 실행이 필요한 지적은 없다.
- 결론: 필수 0, 권장 4. 정확성·보안·규약 통과.

## 1. 변경 범위 (S1, D5)

- main: `category/` 18파일(code, controller, domain, dto, repository, service)과 `V3__create_categories.sql`. test: `category/` 12파일, `FlywayMigrationTest`(V3 이력 1줄 추가).
- `transaction` 패키지, V4, `CategoryUsageHandler`, transaction-count API, `transactionAction`·`targetCategoryId` 쿼리, 태그: 없음.
- `user/`, `global/` main 코드 변경 없음(`git diff --stat` 0). user 패키지에 `import com.cashnest.category` 없음.
- D5: `Category`는 `Long userId`(`updatable = false`)이고 연관관계·컬렉션 없음.

## 2. V3 마이그레이션 (필수 대상)

- 테이블·컬럼·타입: §4 표와 같다(`default_categories`, `categories`, VARCHAR 길이 20/20/20/30, `TIMESTAMPTZ NOT NULL`, IDENTITY PK).
- 제약·인덱스 이름: `uk_default_categories_type_sort_order`, `ck_default_categories_{type,color,icon}`, `fk_categories_user`, `uk_categories_id_user_id`, `ck_categories_{type,color,icon}`, `idx_categories_user_id_type_sort_order (user_id, type, sort_order)`. §4와 같다. categories에 sort_order 유일 제약이 없는 것도 §4(동시 생성 허용)와 같다.
- CHECK 목록: 색 12, 아이콘 36이 두 테이블 모두 §4 순서·철자와 같고 `CategoryColor`·`CategoryIcon` enum과도 같다.
- 기본 목록 17행: EXPENSE 12, INCOME 5의 이름·순서·sort_order(유형별 1부터)·색/아이콘 짝이 §4 82행과 모두 같다. 가운뎃점은 V3와 문서 모두 U+00B7(UTF-8 `c2 b7`)로 바이트 비교했다(카페·간식, 주거·통신, 의료·건강, 문화·여가 4건).
- 기존 회원 복사 SQL: §4의 SQL과 글자 단위로 같다. 스키마 한정자가 없어 `ExistingMemberMigrationTest`의 별도 스키마(d3_probe)에서도 동작한다.
- 파일 이름·번호: §6(V3, category topic)과 같다.

## 3. 소유권 (필수 대상)

- 목록: `findAllOrdered`의 where에 `category.userId.eq(userId)` 필수 조건. 다른 회원 행 미노출 테스트 있음.
- 수정·삭제: `findByIdAndUserId(id, userId)`로만 찾고 없으면 404 `CATEGORY_NOT_FOUND`. 존재 여부를 드러내지 않는다(없는 id와 다른 회원 id가 같은 응답).
- 마지막 1개 검사: `countByUserIdAndType(userId, target.getType())`로 같은 회원·같은 유형만 센다. 다른 유형·다른 회원 행을 세지 않는 테스트(`lastCheckCountsOnlyTheSameType`, `lastCheckIgnoresOtherMembersRows`) 있음.
- 검사 순서: 소유(404) → 마지막 1개(409) → 삭제 flush(409 IN_USE). §4 삭제의 순서 중 이 topic 범위와 같다.
- userId는 `@AuthenticationPrincipal Long userId`로만 받고 요청 DTO에 userId 필드 없음.

## 4. 가입 복사 리스너

- `DefaultCategoryCopyListener`: 동기 `@EventListener`(`@TransactionalEventListener`·`@Async` 아님). `UserService.register`의 `@Transactional` 안에서 `publishEvent`하므로 같은 트랜잭션에서 실행되고, `saveAllAndFlush`로 그 자리에서 실패를 받아 가입이 롤백된다. `failingCopyRollsBackTheSignup`(DB CHECK로 실패 유도)이 users 0건을 확인한다.
- category → user 방향으로 `UserRegisteredEvent`만 import. 역방향 없음.

## 5. FK 위반 변환 (X4)

- `CategoryService.delete`: `delete` 뒤 `flush`에서 받은 `DataIntegrityViolationException`의 원인 사슬에서 Hibernate `ConstraintViolationException.getConstraintName()`이 `fk_transactions_category`일 때만 409 `CATEGORY_IN_USE`, 아니면 그대로 다시 던진다. BE 구조 §2(제약 이름으로 구별, 서비스가 변환)와 같다.
- 실제 복합 FK에서의 동작: PostgreSQL은 FK 위반(23503)에 컬럼 수와 관계없이 제약 이름을 `ServerErrorMessage`로 주고, Hibernate PostgreSQL 방언은 그 값을 constraint name으로 쓴다. 따라서 V4의 `fk_transactions_category (category_id, user_id)`에서도 같은 이름으로 걸린다고 판단한다. 다만 지금 테스트는 단일 컬럼 FK로만 확인한다(R2).
- PL의 probe 테이블 결정: V4가 없는 상태에서 제약 이름 기반 변환을 검증하는 유일한 방법이라 타당하다. `@AfterEach`에서 DROP하므로 다른 테스트에 남지 않는다. `uk_categories_id_user_id`가 V3에 있으므로 probe를 실제와 같은 복합 FK로 만들 수 있다(R2).
- "다른 위반은 그대로" 경로는 테스트가 없다(R3).

## 6. DTO·오류 형식

- 생성·수정 요청: compact constructor에서 trim 후 `@NotBlank`·`@Size(max = 20)` 검사. 메시지가 API 계약 §3 문구와 같다. `@NotNull` 메시지(유형·색상·아이콘) 같다.
- 본문 enum 오류: Jackson 역직렬화 실패 → `HttpMessageNotReadableException` → `handleExceptionInternal` 400 `BAD_REQUEST`(details 없음). 계약 §1과 같다.
- 쿼리 `type` 오류: `@Valid @ModelAttribute CategoryListQuery` 바인딩 실패 → `MethodArgumentNotValidException` → 400 `INVALID_INPUT` + details(field `type`, "형식이 올바르지 않습니다."). `unknownTypeValueGivesInvalidInputWithDetails`가 STRICT 비교로 확인한다.
- 응답: `CategoryResponse` 필드 `id, type, name, color, icon`(sortOrder 비노출)로 계약과 같다. 201/200/204 상태 코드 같다.
- 예외 코드 3개의 code·상태·message가 계약 §6과 같다.

## 7. BE 규약

- Repository: JPA(`CategoryRepository`)와 QueryDSL(`CategoryQueryRepository`/`Impl`, `@Repository`)을 나누고 서비스에 각각 주입. 파생 쿼리는 조건 2개 이하. `@Query`·native 없음. 동적 조건 `BooleanExpression`(null이면 무시).
- Entity: protected 기본 생성자, 정적 팩토리, setter 없음, 수정은 `CategoryUpdate` 객체로. `DefaultCategory`는 `@Immutable`이고 생성 메서드 없음(읽기 전용).
- 변환: 응답 `from`, 수정 `toUpdate` 있음. 생성 `toEntity` 없음(R1).

## 8. 지적

### 필수
없음.

### 권장
- R1 `cashnest-backend/src/main/java/com/cashnest/category/service/CategoryService.java:41` — 생성 시 서비스가 `Category.create(userId, request.type(), request.name(), ...)`를 직접 조립한다. DTO 변환 규칙 2(요청 record가 `toEntity`를 가진다)와 다르다. 수정: `CategoryCreateRequest`에 `toEntity(Long userId, int sortOrder)`를 두고 서비스는 `request.toEntity(userId, sortOrder)`를 호출. 동작은 같고 테스트 변경 없음.
- R2 `cashnest-backend/src/test/java/com/cashnest/category/CategoryDeleteApiTest.java:176`, `:195` — probe의 FK가 단일 컬럼 `(category_id) REFERENCES categories(id)`라 V4의 실제 복합 FK와 모양이 다르다. 수정: probe에 `user_id BIGINT NOT NULL` 컬럼을 두고 `CONSTRAINT fk_transactions_category FOREIGN KEY (category_id, user_id) REFERENCES categories (id, user_id)`로 만든다(`uk_categories_id_user_id`가 V3에 있어 바로 가능). transaction topic 전에 변환 경로를 실제 형태로 확인할 수 있다. 이 topic에서 하지 않으면 transaction topic의 수용 기준(§4 삭제 필수 테스트 4)에서 확인.
- R3 `cashnest-backend/src/main/java/com/cashnest/category/service/CategoryService.java:63` — 제약 이름이 다른 FK 위반을 409로 바꾸지 않고 다시 던지는 분기에 테스트가 없다. 수정: probe에 다른 이름(예: `fk_probe_other`)의 FK를 만들어 DELETE가 409 `CATEGORY_IN_USE`가 아님(500 `INTERNAL_ERROR`)과 행이 남음을 확인하는 테스트 추가.
- R4 `cashnest-backend/src/main/java/com/cashnest/category/repository/CategoryQueryRepositoryImpl.java:27` — type 없는 목록의 'EXPENSE 먼저'가 `category.type.asc()`의 문자열 정렬('EXPENSE' < 'INCOME')에 기대고 있다. 동작은 맞고 `withoutTypeReturnsExpenseFirstThenIncome`이 회귀를 잡지만 의도가 코드에 드러나지 않는다. 수정: 한 줄 주석으로 의존을 적거나 유형 순서를 명시하는 식으로 정렬. `DefaultCategoryRepository.findAllByOrderByTypeAscSortOrderAsc`도 같은 의존이지만 복사 결과에는 영향 없음.
