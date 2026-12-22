# be-swagger-check PL 보고 (swagger 검증 메서드 노출 확인)

- 통합 브랜치: `develop-be-swagger-check` (분기 ee34cc4 `develop-ledger` → 끝 175aa77)
- 근거: CTO 제안 `swagger-doc-verified`의 사용자 결정 A-3(먼저 확인한 뒤 -r2). `cashnest-backend/docs/api/02-swagger.md`의 `⚠ 검증 전` 항목 중 `LedgerSearchCondition`의 `@AssertTrue` 메서드가 쿼리 파라미터로 노출되는지 확인
- 시작 전 환경: Docker `cashnest-postgres` healthy, D: 디스크 여유 309G(사용률 36%)
- task: be-swagger-check, design: none, test-first: integrated(테스트 단언 추가뿐이고 동작 변경 없음, 사전 검토 대상 아님)

## 작업 분리
| 단위 | 브랜치 | 범위 |
|---|---|---|
| PL 직접 | develop-be-swagger-check | `OpenApiDocsTest`에 단언 1개 추가 |

테스트 메서드 하나(7줄) 추가라서 PA를 따로 호출하지 않았다. 메인 세션 지시서가 이 범위를 직접 지정했다. PA worktree를 만들지 않았으므로 정리할 PA 브랜치도 없다.

## 결과
- **노출되지 않는다.** `GET /api/ledgers`의 parameters에 `dateRangeValid`·`sortValid`가 없다. `@Schema(hidden = true)` 없이도 springdoc `@ParameterObject` 전개가 record 구성 요소(필드)만 파라미터로 만든다.
- 추가 단언(175aa77 `test:`): `validationOnlyMethodsAreNotQueryParameters`
  - parameters에 `from`, `to`, `type`, `categoryId`, `tagId`, `keyword`, `page`, `size`, `sort`가 있다
  - `dateRangeValid`, `sortValid`는 없다
  - 기존 단언은 바꾸지 않았다.
- 코드 수정: 없음(단언이 처음부터 통과).
- 다른 `@ParameterObject` 쿼리 객체 확인: `CategoryListQuery`, `CategoryDeleteQuery`, `TagSearchCondition`, `DailySummaryQuery`에는 `@AssertTrue`나 `isXxx()` getter가 없다. `CategoryDeleteQuery`는 클래스 수준 제약(`@ValidCombination`)이고 `isValid`는 내부 validator 클래스의 메서드라 bean 속성이 아니다. 같은 단언이 필요하지 않아 추가하지 않았다.

## 검증
| 항목 | 커밋 | 명령 | 종료 코드 | 결과 |
|---|---|---|---|---|
| 대상 테스트 | 175aa77 | `cd cashnest-backend; ./gradlew test --tests '*OpenApiDocsTest'` | 0 | OpenApiDocsTest 11 tests, 실패 0 (새 단언 포함, XML 확인) |
| 전체 빌드 새 실행 | 175aa77 | `cd cashnest-backend; ./gradlew build --rerun-tasks` | 0 | BUILD SUCCESSFUL 3m56s, 446 tests, 실패 0·오류 0·스킵 0 (build/test-results/test XML 합산) |

- 변경 파일: `git diff --name-only ee34cc4...HEAD` 결과 `cashnest-backend/src/test/java/com/cashnest/global/config/OpenApiDocsTest.java` 하나. 보호 경로 변경 없음.
- 작업 트리에 이 작업과 무관한 미추적 폴더 `docs/reports/cto/proposals/comment-convert-fe-done/`가 생겼다(다른 세션 산출물로 보임). 건드리지 않았다.
- 로컬 실행 확인: API·화면 동작 변경이 없어 생략.
- Reviewer: 호출하지 않았다. 필수 리뷰 대상이 아니고 테스트 단언 7줄 추가뿐이며 운영 코드 변경이 없다.

## 후속(사용자 결정)
- `02-swagger.md`의 `⚠ 검증 전` 표기 해소와 swagger-doc-verified -r2 제안은 CTO 몫이다. 이 결과(노출 안 됨, 단언 175aa77)를 근거로 쓸 수 있다.

## 시간·재호출(03-step-feedback.md 6절)
| 구분 | 내용 |
|---|---|
| 대상 테스트 | 1m3s (Gradle 출력) |
| 전체 빌드 | 3m56s (Gradle 출력) |
| 재호출·수정 횟수 | 0 |
| 그 밖의 시간 | 미측정 |
