# 리뷰: ledger PA3·PA4·PA2 통합 (카테고리 삭제 거래 처리·ledger-count, daily-summary, 검색·태그 자동완성)

- 대상: `develop-ledger` `ba6d73d..6a7f725` (PA3 75bef26·2f379e6 → 3b71de2, 병합 5d093dc / PA4 6b362b8 → 5cbf6a1, 병합 e650548 / PA2 ee97df9 → 40a208a·eeeba1d, 병합 6a7f725)
- 필수 리뷰 사유: 데이터 소유권 검증(벌크 UPDATE/DELETE, 검색·태그·통계 조회)
- 기준: PL 보고 `docs/reports/pl/2026-12-17-ledger.md`(2절 결정, 9절 재개), 기획 `docs/reports/pm/2026-12-17-ledger.md`(Q1~Q7, G7·G8, K1~K11, DS1~DS7), `docs/project/03-api-contract.md` §1·§3·§4·§5, `docs/project/04-data-model.md` §4 삭제·§5, BE `persistence/01-repository.md`, `dto/01-record.md`, `dto/03-validation.md`
- 결론: **필수 1, 권장 5**. 소유권·계약·응답 형식은 문서와 일치한다. 기획 K4와 Repository 규칙 8이 요구하는 벌크 연산 전후 flush/clear가 빠져 있다.
- 재리뷰(2026-12-21, `6a7f725..7137503`): **F1 해소, 새 필수 지적 없음**. 아래 '재리뷰' 절 참고.

## 실행 증거 (재사용, 추가 실행 없음)

| 영역 | 상태 | 명령 | 결과 | 소유 |
|---|---|---|---|---|
| BE | 6a7f725 병합 직전 작업 트리 | `env -u OPENAI_API_KEY ./gradlew build` | 종료 0, 435 tests 실패·오류 0 | PL |
| FE | 6a7f725 | `npm test` / `npm run build` | 종료 0 (35 files/320), 종료 0 | PL |

FE 변경은 주석 2줄뿐이다. 지시대로 테스트 전체 실행은 하지 않았고, 조회 명령(`git diff`, `git log`, `git grep`)만 썼다.

## 중점 확인 결과

### 1. 소유권(userId) — 통과
- PA3 `countByCategory`·`moveToCategory`·`deleteByCategory`: where에 `ledger.userId.eq(userId)`가 있다. `deleteTagLinksByCategory`는 서브쿼리(`ledger.userId = ? and ledger.category.id = ?`)로 내 거래의 연결만 지운다.
- 이동 대상: `categoryRepository.findByIdAndUserId(targetId, userId)`로 찾고, 없거나 다른 회원 것이면 404 `CATEGORY_MOVE_TARGET_NOT_FOUND`. 자기 자신·다른 유형은 400 `CATEGORY_MOVE_TARGET_INVALID`. 검사 순서(쿼리 값 → 소유 → 마지막 1개 → 대상 → 사용 여부)가 데이터 모델 §4·K3과 같다.
- ledger-count: `findOwned` 뒤 userId 조건 건수(K1).
- 검색: `BooleanBuilder(ledger.userId.eq(userId))`에서 시작. 다른 회원의 categoryId·tagId는 0건(tagId는 `exists` 서브쿼리 + 바깥 userId 조건).
- 태그 자동완성: `tag.userId.eq(userId)` + `ledger_tags` 내부 조인(연결 0건 제외).
- daily-summary: `ledger.userId.eq(userId)` + `between(1일, 말일)`.
- 서명된 userId는 모두 `@AuthenticationPrincipal`에서 온다. 새 엔드포인트의 401 테스트 있음(PL 6절).

### 2. LedgerQueryRepository(+Impl) 병합 — 통과
- 인터페이스·구현에 PA3 4개(`countByCategory`, `moveToCategory`, `deleteTagLinksByCategory`, `deleteByCategory`)와 PA2 `search` + private 보조 메서드(`withTags`, `searchFilter`, `searchOrders`)가 모두 있다. import는 합집합이고 중복·누락이 없다(빌드 통과).
- 의미 충돌 없음: PA2 검색은 읽기 전용, PA3 벌크는 카테고리 삭제 흐름에서만 호출된다. 같은 이름·시그니처 충돌 없음.

### 3. native 쿼리·보호 경로·서명 — 통과
- `git grep "nativeQuery|createNativeQuery|@Query"` (main): `@QueryProjection` 1건만, native·문자열 JPQL 없음.
- 보호 경로(`.claude/`, `docs/`, 영역 `docs/`, `CLAUDE.md`, `src/main/resources`) diff 0줄.
- 범위 커밋 메시지에 `Co-Authored-By`·`Generated with` 없음.
- K11: `transaction` 검색 결과는 모두 DB 트랜잭션 의미(주석·테스트). category 패키지의 `com.cashnest.ledger`·`statistics` import 0건, ledger의 `statistics` import 0건(K8, DS1).

### 4. 오류 형식·details field — 통과
- `CategoryDeleteQuery` 클래스 제약은 `addPropertyNode("targetCategoryId")`로 field 오류를 만들고, `GlobalExceptionHandler`는 `getFieldErrors()`만 쓰므로 field = `targetCategoryId`(계약 §3 "details field는 쿼리 이름"). 문구 두 개는 PL 확정 문구와 같다. STRICT 테스트 3건(MOVE만, DELETE+대상, 대상만).
- 검색: from > to → `dateRangeValid`, 범위 밖 from·to → 파라미터 이름 + "형식이 올바르지 않습니다."(`@SearchDate`, Q4), 51자 keyword → `keyword` + 계약 문구. sort 허용 밖 → 400 `INVALID_INPUT`(field `sortValid`, 코드만 단언 허용, PL 6절).
- daily-summary: `@Pattern("^20\d{2}-(0[1-9]|1[0-2])$")` → field `yearMonth`, "형식이 올바르지 않습니다."(DS6 결정, 계약 §5).
- 태그: `@Size(max=20)`이 NFC·strip 이후 값에 적용된다(compact constructor가 검증보다 먼저 실행).

### 5. PA3 미검증 가정
- (a) MOVE + 숫자가 아닌 targetCategoryId: 테스트 없음. 코드상 변환 실패는 binding failure로 `GlobalExceptionHandler.reasonOf`가 "형식이 올바르지 않습니다."를 쓰므로 field `targetCategoryId`의 400 `INVALID_INPUT`이 된다. 다만 record 생성자 바인딩에서 변환 실패 뒤 클래스 제약이 함께 돌면 같은 field에 "거래를 옮길 카테고리를 선택해주세요."가 하나 더 붙을 수 있다(Spring의 생성자 바인딩 실패 시 검증 생략 여부에 따라 다름). 계약 §1 14행과 어긋날 수 있으므로 테스트로 고정할 것을 권장한다(R1).
- (b) `updatedAt`: `Instant.now()` 직접 설정. JPA Auditing에 `DateTimeProvider`가 없어 시스템 시계를 쓰므로 현재 동작은 Auditing과 같다. Repository 규칙 8 예시는 `Instant.now(clock)`이다(R2). flush/clear 누락은 필수 F1.
- (c) 태그 연결 → 거래 순서로 삭제(데이터 모델 §4·K5와 같음). 롤백: 핸들러의 `@Transactional`(REQUIRED)이 `CategoryService.delete`의 트랜잭션에 참여한다. 카테고리 flush 위반(409)과 이동 중 대상 삭제(404) 모두 테스트가 행·연결·updated_at 복원을 단언한다(`moveIsRolledBack…`, `deleteIsRolledBack…`, `moveTargetDeletedMeanwhile…`). `@Repository` 예외 변환으로 벌크 DML의 제약 위반이 `DataIntegrityViolationException`으로 와서 `fk_ledgers_category` 판정이 동작한다.

### 6. PA2 — 통과
- `LikePattern`: `!`→`!!`를 먼저 바꾼 뒤 `%`·`_`를 바꿔 이중 이스케이프가 없다. 검색은 `contains`, 태그는 `startsWith`, 둘 다 `likeIgnoreCase(pattern, '!')`. `!`·`\` 포함 테스트 있음(Q3).
- 태그 자동완성: 같은 이름 우선(`CASE lower(name)=lower(keyword)`) → `max(ledger_tags.created_at) desc` → `id asc`, `limit 20`이 같은 이름 태그를 포함한 개수다(G8). 내부 조인으로 연결 0건 태그는 같은 이름이어도 나오지 않는다. 그룹 단위라 같은 태그가 두 번 나오지 않는다.
- Q6: 페이지 조회(카테고리 fetch join) 1 + count 1 + 태그 fetch join `in` 1. 두 번째 쿼리가 이미 관리 중인 거래의 `tagLinks`를 채운다는 가정은 Hibernate Statistics 테스트(1건·30건 statement 수 같음, ≤3)로 확인됐다. 정렬은 허용 목록(`ledgerDate`, `amount`) → 끝에 `id desc`(규칙 7). 반복 sort 파라미터 분해 수정(eeeba1d) 확인.

### 7. PA4 — 통과
- 기본 월: `YearMonth.now(clock)`, `ClockConfig`가 `Asia/Seoul`. 고정 Clock(2028-02-29T15:30Z → 2028-03) 테스트 있음.
- 월 경계: `atDay(1)`~`atEndOfMonth()` 양 끝 포함, 전월 말일·다음 달 1일·윤년 테스트 있음(DS2).
- 합계: `CASE … sumLong().coalesce(0L)`, 응답 `long`, 월 합계는 항목 합(Java `long`). 거래당 상한 10^10이라 오버플로 여지 없음. 40억·60억 테스트 있음.

## 지적

### 필수

**F1. 벌크 연산 전후 flush/clear 누락** — `cashnest-backend/src/main/java/com/cashnest/ledger/repository/LedgerQueryRepositoryImpl.java:57`, `:67`, `:78` (재리뷰에서 해소)
- 근거: Repository 핵심 규칙 8("벌크 연산 전후로 영속성 컨텍스트를 flush/clear한다"), 데이터 모델 §4 삭제 "트랜잭션"(Repository 규칙 8의 flush/clear), 기획 K4("Repository 규칙 8 flush/clear"). 세 곳 모두 명시한 수용 기준인데 `moveToCategory`·`deleteTagLinksByCategory`·`deleteByCategory` 어디에도 `flush`/`clear`가 없다.
- 영향: 지금 호출 흐름(카테고리 삭제)은 영속성 컨텍스트에 Ledger가 없어 결과가 틀리지 않는다(테스트 green). 그러나 `CategoryUsageHandler`는 공개 Bean이라 같은 트랜잭션에서 Ledger를 먼저 읽은 호출자가 생기면 옮기기 전 카테고리·지운 거래가 남은 Entity를 보게 된다. 규칙이 막으려는 바로 그 상황이다.
- 수정: 규칙 8 예시처럼 `EntityManager`를 주입해 각 벌크 메서드 실행 전 `entityManager.flush()`, 실행 후 `entityManager.clear()`(또는 `LedgerCategoryUsageHandler`에서 이동·삭제 묶음 전후에 한 번씩). `clear` 뒤 `CategoryService.delete`의 `categoryRepository.delete(target)`는 분리된 Entity를 받지만 `SimpleJpaRepository.delete`가 `find`/`merge` 후 삭제하므로 동작한다. 기존 PA3 테스트(이동·삭제·롤백 3종)가 그대로 green인지 확인한다. 테스트 diff는 필요 없다.

### 권장

**R1. MOVE + 숫자가 아닌 targetCategoryId 응답 테스트 추가** — `cashnest-backend/src/test/java/com/cashnest/ledger/CategoryLedgerDeleteApiTest.java` (8) 구간(약 282~306행 근처)
- `?ledgerAction=MOVE&targetCategoryId=abc` → 400 `INVALID_INPUT`, details가 `[{ field: "targetCategoryId", reason: "형식이 올바르지 않습니다." }]` 한 개인지 STRICT로 고정한다. 클래스 제약 문구가 더해지면 계약 §1 14행과 어긋나므로, 그때는 `CombinationValidator`가 binding 실패를 구별하지 못하는 점을 PL에 보고한다.

**R2. 벌크 UPDATE의 updated_at에 Clock Bean 사용** — `LedgerQueryRepositoryImpl.java:61`
- 규칙 8 예시는 `Instant.now(clock)`. 현재는 Auditing도 시스템 시계라 결과가 같지만 테스트에서 Clock을 고정해도 이 값만 따로 움직인다. F1 수정 때 `Clock`을 함께 주입하면 비용이 적다.

**R3. DailyItem projection 방식** — `cashnest-backend/src/main/java/com/cashnest/statistics/repository/DailySummaryQueryRepositoryImpl.java:29`
- `dto/01-record.md` 규칙 4는 집계·`groupBy`이거나 금액 계산 결과면 `@QueryProjection`을 쓰도록 한다. `DailyItem`(groupBy, 금액 합)은 해당하는데 `Projections.constructor`를 썼다. 같은 타입(`long` income·expense) 순서 오류는 두 방식 모두 못 잡고 값 테스트(40억·60억, 수입·지출 다른 값)가 있어 결과 위험은 낮다. 규칙에 맞추려면 `DailyItem` 생성자에 `@QueryProjection`.

**R4. 규칙 충돌 보고: 필드 간 조건의 field 이름** — `cashnest-backend/src/main/java/com/cashnest/category/dto/CategoryDeleteQuery.java:14`, `:34`
- BE `dto/03-validation.md` 규칙 6은 필드 간 조건을 `@AssertTrue`(field = 메서드 이름)로 하라고 하고, 계약 §3은 details field를 쿼리 이름(`targetCategoryId`)으로 정한다. 연동은 계약이 우선이라 구현(클래스 레벨 제약 + `addPropertyNode`)이 맞다. 다만 규칙 6에 이 예외가 없으므로 CTO 문서 후보로 올린다(README '규칙 충돌').

**R5. 이력의 WIP 커밋** — 5cbf6a1 `WIP: statistics daily-summary 구현…`
- PL 보고 9절에 기록된 대로다. 커밋 메시지 규칙 위반 조항은 찾지 못했으나, 통합 브랜치 이력에 '테스트 미검증' 문구가 남는다. develop 병합 때 병합 커밋 메시지에 "5cbf6a1은 이후 22 passed로 확정"을 적는 정도를 권한다.

## 참고 (지적 아님)
- `LedgerSearchCondition`의 size 상한을 `spring.data.web.pageable.max-page-size` 대신 DTO에서 처리한다. 계약의 결과(101 → 100)와 같다.
- 검색 count 쿼리는 첫 페이지가 size보다 작아도 실행된다(`PageableExecutionUtils` 미사용). Q6 쿼리 수 기준(≤3) 안이다.
- PA4 첫 build의 `UsersMeApiTest.tamperedSignatureReturnsUnauthorized` 간헐 실패는 auth 테스트 영역이며 이번 범위 밖이다(PL 9절과 같은 판단).

## 재리뷰 (2026-12-21): F1

- 대상: `develop-ledger` `6a7f725..7137503` (PA3 수정 12446b7, 병합 7137503). 변경 파일 1개: `cashnest-backend/src/main/java/com/cashnest/ledger/service/LedgerCategoryUsageHandler.java`.
- 범위: F1 해소 여부만. 권장 R1~R5는 대상 아님.
- 실행 증거: 테스트를 실행하지 않았다(PL이 통합 build를 따로 돌림). 판정은 diff와 코드 정독 근거다. green 확인은 PL build 결과로 대신한다.
- 판정: **F1 해소. 새 필수 지적 없음.**

### 확인 내용
1. **규칙 8 문구와 일치** — `moveLedgers`(:31~36)는 `flush()` → `moveToCategory` → `clear()`, `deleteLedgers`(:39~45)는 `flush()` → `deleteTagLinksByCategory` → `deleteByCategory` → `clear()`. "실행 전 flush, 실행 후 clear"를 만족한다. 삭제는 두 벌크 사이에 Entity 조회가 없으므로 묶음 전후 한 번씩으로 충분하다(이전 리뷰 수정안의 두 번째 선택지). 규칙 예시는 Repository Impl 안에 두지만 규칙 본문은 위치를 정하지 않는다. 핸들러 클래스에 `@Transactional`이 있어 "Service 메서드에 `@Transactional`" 조건도 맞다.
2. **`EntityManager` 주입** — 생성자 주입은 `QuerydslConfig`와 같은 방식이고 Spring이 넣는 공유(트랜잭션 바인딩) 프록시라 `CategoryService.delete`의 트랜잭션과 같은 영속성 컨텍스트를 쓴다.
3. **clear 이후 `categoryRepository.delete(target)`(CategoryService:68)** — clear로 `target`은 분리된다. `SimpleJpaRepository.delete`는 `find`로 존재를 확인한 뒤 `em.contains`가 거짓이면 `merge`해 관리 상태로 만든 다음 `remove`한다. `Category`에 `@Version`이 없고 `target`에 변경이 없어 merge가 UPDATE나 낙관적 락 예외를 만들지 않는다. SELECT 1회가 늘어날 뿐이다. 이후 `categoryRepository.flush()`(:70)는 Repository 프록시를 거치므로 `fk_ledgers_category` 위반 → `DataIntegrityViolationException` → 409 `CATEGORY_IN_USE` 변환은 그대로다. NONE 경로는 핸들러를 부르지 않아 clear가 없고 이전과 같다.
4. **이동 중 FK 위반 → `CATEGORY_MOVE_TARGET_NOT_FOUND`(CategoryService:85~93)** — 위반은 `moveToCategory` 실행에서 던져지고 `clear()`보다 앞이다. 예외 경로·변환은 바뀌지 않는다. `to`는 clear 뒤 분리되지만 이후에 쓰이지 않는다.
5. **롤백** — 핸들러는 REQUIRED로 같은 트랜잭션에 참여한다. flush/clear는 트랜잭션 경계를 바꾸지 않으므로 409·404 경로의 전체 롤백(행·태그 연결·updated_at 복원)은 이전과 같다.
6. **clear로 미반영 변경을 잃는지** — 앞의 `flush()`가 대기 중인 변경을 모두 반영한 뒤 벌크만 실행하고 clear하므로 그 사이에 생기는 Entity 변경이 없다. 잃는 변경이 없다. 현재 호출 흐름(`findOwned` → `countByUserIdAndType` → 대상 조회)에는 앞선 dirty 변경도 없다.

### 참고 (지적 아님)
- 핸들러의 `entityManager.flush()`는 `@Repository` 예외 변환을 거치지 않아, 앞선 미반영 변경이 제약을 위반하면 `DataIntegrityViolationException`이 아니라 JPA 예외로 나온다. 현재 호출자에는 미반영 변경이 없어 영향이 없다. 나중에 핸들러 앞에서 Entity를 바꾸는 호출자가 생기면 그 서비스에서 먼저 Repository `flush()`로 위반을 받는다(BE `01-stack-and-structure.md` 80행 방식).
