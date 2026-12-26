# dashboard-fix PL 통합 보고 (리뷰 권장 사항 코드 수정)

- task: `dashboard-fix` / 통합 브랜치 `develop-dashboard-fix`(develop 6dc138f에서 분기. `develop-<topic>` 규칙에 맞음)
- 근거: 사용자 지시(2026-12-26) "리뷰 받아"에서 "권장 사항 수정 후 재리뷰"를 선택했다. 승인된 dashboard 범위 안의 후속 수정이라 기존 기획을 그대로 쓴다(02-workflow 6절). PM 호출은 없고 `design: none`이다.
- 리뷰 보고: `docs/reports/review/2026-12-26-dashboard.md`(1·2차 R2·R3·R4, CategoryIconView 메모), `docs/reports/review/2026-12-26-dashboard-3.md`(3차 R4)
- 범위 밖(CTO 별도 처리): package-lock libc 필드, pa.md heredoc, 스켈레톤 문서 동기화, `ProgressBarContainer` 이름, 1·2차 R5와 3차 R5

## 1. 작업 분리

| PA | 브랜치 | 범위 | test-first | 사유 |
|---|---|---|---|---|
| PA1 | `develop-dashboard-fix-PA1` | BE statistics: R2·R3·R4 | `none` | 동작이 바뀌지 않는 리팩터링이다. 기존 저장소·API 테스트(응답 icon 문자열 단언 포함)가 회귀를 막는다 |
| PA2 | `develop-dashboard-fix-PA2` | FE: CategoryIconView 대체 아이콘, CategoryPicker 테스트 단언 | `integrated` | 오류 처리 한 곳의 작은 수정이고 필수 리뷰 대상이 아니다 |

두 PA는 폴더가 겹치지 않아(BE와 FE) 병렬로 진행했다. 공유 파일은 없다.

## 2. 결과

### PA1 (6bd6b6d, hook ✅ 21:06:55)
- R3: `CategoryExpenseRow`를 `statistics/repository/`에서 `statistics/dto/`로 옮겼다.
- R2: Tuple 수동 매핑을 없앴다. record의 `icon` 타입은 `CategoryIcon` enum이고, compact constructor에 `@QueryProjection`을 붙였으며, 저장소는 `new QCategoryExpenseRow(...)`를 쓴다. `name()` 변환은 `CategoryStatisticsService`의 응답 Item 두 곳으로 옮겼다.
  - 방식 선택 근거: 리뷰는 `Projections.constructor`를 예로 들었다. 하지만 이 쿼리는 `dto/01-record.md` 규칙 4의 표에 해당하므로(집계·groupBy, 생성자 인자 6개, 금액 합계) 문서는 `@QueryProjection`을 정한다. 사용자 지시의 "BE 규칙 문서의 조회 매핑 방식에 맞게"에 따라 규칙 4를 적용했고, 선례는 `ledger/dto/TagSuggestionResponse`다. Reviewer가 이 판단을 확인해 주면 좋다.
- R4: `DEFAULT_TREND_MONTHS`를 인스턴스 필드 위로 올렸고 `BooleanExpression`을 import로 바꿨다.
- 테스트 파일은 바꾸지 않았다. 기존 테스트가 `CategoryExpenseRow`를 직접 참조하지 않는다.

### PA2 (6eb17b3 test → 6084e42 fix, hook ✅ 21:05:34)
- `CategoryIcon.view.tsx`: `CATEGORY_ICONS[icon] ?? CATEGORY_ICONS.ELLIPSIS`
  - 대체 아이콘 기준: 04-data-model §4, design `category-r3`, `dashboard-r2`를 확인했지만 대체 규칙은 없었다(PL과 PA 모두 확인).
  - 그래서 시각 변경이 가장 작은 쪽으로 기존 목록의 ELLIPSIS('기타'에 쓰는 아이콘)를 골랐다. 원·배경색·크기·글자색은 그대로다.
- 테스트 `CategoryIcon.view.test.tsx` 'falls back to the ellipsis icon for an unknown code…'
  - red: 렌더 오류 `Element type is invalid … got: undefined`, 종료 1, 22건 중 1건 실패.
  - green 후 통과한다.
- `CategoryPicker.view.test.tsx` 'shows no skeleton for an empty list or a failed lookup'
  - `mockRejectedValueOnce`로 다시 렌더해 '다시 불러오기'가 나온 뒤 `queryByRole('status')`가 null인지 단언한다.
  - 기존 동작을 확인하는 단언이라 red 단계부터 통과했다(정상).
- PL 확인
  - 테스트 커밋 6eb17b3이 구현보다 앞선다. 구현 커밋 6084e42는 `CategoryIcon.view.tsx` 1파일만 바꾸며 테스트 diff가 없다.
  - 단언을 삭제·완화한 곳이 없다.

## 3. 병합과 보호 경로

- 병합 전 `git diff develop-dashboard-fix develop-dashboard-fix-PA<N> --stat`로 확인했다.
  - PA1은 `cashnest-backend/src/main/java/com/cashnest/statistics/` 6파일, PA2는 `cashnest-frontend/src/features/category/components/` 3파일이다.
  - 보호 경로(`docs/project`, `cashnest-*/docs`, CLAUDE.md, `.claude/`, harness.config.json, package*.json)는 바뀌지 않았다.
- 병합 커밋
  - `392139f`: PA1, `--no-ff`
  - `acce829`: PA2, `--no-ff`
  - 충돌이 없었고 서명도 없다.
- develop 대비 변경: 9파일, +48/−20

## 4. 통합 검증 (PL, 메인 작업 폴더, 커밋 acce829, 2026-12-26 KST)

| 명령 | 종료 코드 | 결과 |
|---|---|---|
| `cd cashnest-backend && ./gradlew build` (21:07:07~21:08:51) | 0 | BUILD SUCCESSFUL. test-results 합계 515건, skip 0, 실패 0, 오류 0 |
| `cd cashnest-frontend && npm test` | 0 | 79파일, 694건 통과 |
| `cd cashnest-frontend && npm run build` | 1 | `BE_INTERNAL_URL`이 없어 next.config rewrite 검증에서 실패했다. 환경 문제이며 코드와 관계없다(이전 보고와 같은 방식) |
| `rm -rf .next/dev` 후 `BE_INTERNAL_URL=http://127.0.0.1:8081 npm run build` | 0 | Compiled successfully, TypeScript 통과, 정적 페이지 10/10 |

- 실행 로그는 scratchpad에 있다(git 미포함). FE `node_modules`는 기존 것을 썼고 package-lock 변경은 없다.
- PA 증거: PA1 `./gradlew build` 종료 0(515건), PA2 `npm test` 종료 0(694건)과 build 종료 0. 통합 결과와 같다.
- 로컬 실행 확인은 하지 않았다. 사유는 다음과 같다.
  - API 응답과 동작이 바뀌지 않는다.
  - icon 응답 문자열은 `CategoryExpensesApiTest`·`CategoryExpenseChangesApiTest`의 STRICT JSON 단언이 실제 DB에서 확인한다.
  - FE 변경은 알 수 없는 코드가 올 때만 동작한다. BE enum 응답으로는 이 경로를 재현할 수 없어 단위 테스트로 확인했다.
- 사용자 브라우저 검수 항목은 없다. 정상 코드에서는 외형이 바뀌지 않는다.

## 5. 정리

- 두 PA worktree는 `git status --porcelain`이 비어 있는 것을 확인한 뒤 `git worktree remove`로 지웠다. 이어서 `git worktree prune`을 실행했다.
  - `git worktree list`에는 메인 작업 폴더만 남았다.
  - `worktrees/` 폴더는 없다.
- 브랜치 삭제(`git branch -d`): `develop-dashboard-fix-PA1`, `develop-dashboard-fix-PA2`, `worktree-agent-*` 2개. 원격에는 올리지 않았다.

## 6. 리뷰 집중 부분

필수 리뷰 대상(인증·보안, 마이그레이션, 하네스)을 바꾼 것은 없다. 확인을 권하는 곳은 다음과 같다.
- `@QueryProjection`을 고른 것이 규칙 4에 맞는지(리뷰 R2는 `Projections.constructor`를 제안했다)
- `CategoryExpenseRow`를 dto로 옮긴 뒤 icon 응답 문자열이 그대로인지
- ELLIPSIS 대체 기준

## 7. 시간·재호출 기록

| 항목 | 내용 |
|---|---|
| PL 시작 | 21:03 KST(브랜치 생성) |
| PA1 | 21:04:13~21:06:55, 구현과 검증. 재호출 0, 구현·테스트·보고 복구 0 |
| PA2 | 21:04:13~21:05:34, 구현과 검증. 재호출 0, 복구 0 |
| 통합 검증 | 21:07:07~21:08:51(BE build). FE test·build 종료 시각은 미측정 |
| 하네스 | PA 대기 중 PL이 중간 보고를 두 번 했다. PL step hook이 step-result 블록을 요구해 blocked 블록을 붙였다. 판정 복구가 아니다 |
