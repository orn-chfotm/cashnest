# dashboard-fix 2차 PL 통합 보고 (CTO 제안 후속 코드 2건)

- task: `dashboard-fix` / 통합 브랜치 `develop-dashboard-fix`(시작 HEAD 9311c1a)
- design: none
- 근거
  - 사용자가 CTO 제안 9건을 승인했다(2026-12-26). 문서·하네스 부분은 CTO가 적용했다(39b42b9, 결과 9311c1a).
  - 이번 작업은 그중 PL 몫인 코드 2건이다.
    - `docs/reports/cto/proposals/fe-progress-bar-naming/proposal.json`
    - `docs/reports/cto/proposals/fe-lockfile-npm-version/proposal.json`
- 승인된 dashboard 범위 안의 후속 수정이라 PM을 호출하지 않았다. 필수 리뷰 대상(인증·보안, DB 마이그레이션, `.claude/` hook·설정)은 바뀌지 않았다.

## 1. 작업 분리

| 단위 | 담당 | 범위 | test-first | 사유 |
|---|---|---|---|---|
| 작업 1 | PA3 `develop-dashboard-fix-PA3` | `src/shared/progress` 훅·view 분리, `layout.tsx` | `none` | 동작 변경이 없는 이름·구조 정리다. 기존 테스트 4건을 단언 그대로 옮겨 회귀를 막는다(제안 4항) |
| 작업 2 | PL 직접 | `package-lock.json` 재생성 | `none` | 코드 변경이 없고 도구가 만드는 파일이다. 제안이 "PL이 lock만 다시 만든다", "마지막 커밋 하나"로 정했다 |

- 순서는 작업 1 병합 뒤 작업 2다(lock 충돌 방지).
- PA 번호는 이 topic의 기존 PA1·PA2 단계 기록과 섞이지 않도록 PA3을 썼다.

## 2. 작업 1: ProgressBarContainer 분리 (PA3)

- 커밋 0d37055. hook 판정 ✅ 성공(22:21:53, `docs/reports/steps/pa/2026-12-26.md`).
- 바뀐 파일
  - `useGlobalProgress.ts`: ProgressBarContainer.tsx에서 rename(62%). 본문(useOptimistic, 등록·해제 useEffect, useSyncExternalStore(subscribe, getCount, () => 0), useProgressVisibility)을 그대로 옮겼고 `boolean`을 반환한다. TSDoc에 "루트에서 한 번만 부른다(setter 등록이 하나뿐이다)"를 적었다.
  - `GlobalProgressBar.view.tsx`: 새 파일. `'use client'`가 있고, `useGlobalProgress()`의 값으로 `<ProgressBarView visible={visible} />`를 그린다.
  - `src/app/layout.tsx`: import와 사용처를 `GlobalProgressBarView`로 바꿨다.
  - `GlobalProgressBar.view.test.tsx`: ProgressBarContainer.test.tsx에서 rename(86%). 바뀐 곳은 import, describe 이름, render 대상 4곳뿐이다. 단언·타이머·it 이름은 그대로다.
- PL 확인
  - `git diff -M`으로 위 내용을 직접 확인했다.
  - `ProgressBar.view.tsx`와 그 테스트는 바뀌지 않았다.
  - `grep -rn ProgressBarContainer cashnest-frontend/src`의 결과는 0건이다(종료 코드 1).
- PA 검증(커밋 0d37055, PA worktree)
  - `npm --prefix cashnest-frontend test`: 종료 0, 79파일 694건
  - `BE_INTERNAL_URL=http://127.0.0.1:8081 npm --prefix cashnest-frontend run build`: 종료 0

## 3. 작업 2: package-lock.json libc 복원 (PL)

- 지시 명령 결과
  - 메인 폴더 `cashnest-frontend`에서 `npx -y npm@11.13.0 install --package-lock-only`를 실행했다.
  - "up to date, audited 410 packages"로 끝났고 lock diff는 없었다. libc는 0곳 그대로였다.
  - npm 11은 lock에 이미 있는 항목을 그대로 믿는다. 그래서 빠진 `libc`를 다시 채우지 않는다.
  - 빠진 항목은 Linux용 바이너리라 macOS의 node_modules에서도 읽을 수 없다.
- 실제로 쓴 방법(lock 내용은 계속 npm이 만든다. 손으로 고치지 않았다)
  1. `git restore --source=3a83547^ -- cashnest-frontend/package-lock.json`로 libc 34곳이 있던 직전 lock(df209f7 계열)을 복원했다.
  2. 같은 `npx -y npm@11.13.0 install --package-lock-only`를 실행했다(종료 0). npm 11이 recharts 3.11.3·react-is 19.3.1과 그 의존성을 다시 계산해 넣었다.
- 확인
  - `git diff --numstat`: `+102 −0`, package-lock.json만 바뀌었다. package.json 변경은 없다.
  - 102줄은 34곳 × `"libc": [`, `"glibc"`·`"musl"`, `],` 3줄이다. 이 줄들을 뺀 diff는 0줄이다.
  - scratchpad에서 같은 절차를 미리 실행했다. 각 lock의 `packages[*].libc`를 지우고 JSON을 비교하니 현재 lock과 같았다(키 순서 포함). 그래서 버전·integrity·resolved 변경은 없다.
  - 실제 결과 파일은 scratchpad 결과와 바이트 단위로 같다(`cmp` 일치).
- 커밋은 04be009 `chore: npm 11로 package-lock.json 재생성(libc 필드 복원)`이다. 본문에 위 절차를 적었고 서명은 없다.
- 리뷰 확인 요청: 지시서의 명령 한 줄과 절차가 다르다. 직전 lock 복원이 한 단계 더 있다. 판정 기준(libc 34곳 추가뿐, 버전·integrity 변경 없음)은 충족한다.

## 4. 병합·정리

- 병합 전 `git diff develop-dashboard-fix develop-dashboard-fix-PA3`
  - 변경은 `cashnest-frontend/src` 4파일이다(rename 2, 추가 1, 수정 1).
  - 보호 경로 변경은 없다.
- `0486eb2`: PA3 `--no-ff` 병합이다. 충돌이 없었고 서명도 없다.
- 9311c1a..04be009 변경은 5파일, +127/−15다.
  - 보호 경로(`docs/project`, `docs/reference`, `docs/ai-feedback`, `docs/README.md`, `harness.config.json`, `.claude/`, CLAUDE.md, `cashnest-*/docs`)와 package.json의 변경은 없다(grep 종료 1).
  - 커밋 본문에 `Co-Authored-By`·`Generated with`가 없다(grep 종료 1).
- 정리
  - worktree `worktrees/agent-aebbd1d415e6307cd`는 `status --porcelain`이 비어 있는 것을 확인하고 `git worktree remove`(종료 0), `git worktree prune`으로 지웠다.
  - 남은 worktree는 메인 폴더뿐이고 `worktrees/` 폴더도 비어 있다.
  - 브랜치 `develop-dashboard-fix-PA3`는 `git branch -d`로 지웠다.
  - `worktree-agent-aebbd1d415e6307cd`(9311c1a를 가리킴. 이미 통합 브랜치 이력에 있다)도 지웠다.
  - 원격 push는 하지 않았다.

## 5. 통합 검증 (PL, 메인 작업 폴더, 2026-12-26 KST, 22:22~22:23)

lock 변경 후, 커밋 04be009와 같은 내용의 작업 트리에서 실행했다(커밋 직후 `git status` clean). node v22.24.0, npm 10.9.9.

| 명령 (cashnest-frontend) | 종료 코드 | 결과 |
|---|---|---|
| `npm ci` | 0 | 설치 완료. 실행 뒤 lock diff는 그대로 +102/−0이다(npm 10의 ci는 lock을 다시 쓰지 않는다) |
| `npm test` | 0 | 79파일, 694건 통과 |
| `rm -rf .next/dev` 후 `BE_INTERNAL_URL=http://127.0.0.1:8081 npm run build` | 0 | Compiled successfully, 정적 페이지 10/10 |

- 로그(git 미포함)
  - `/private/tmp/claude-501/s/247337515144/scratchpad/ci.log`
  - `test.log`, `build.log`, `lock-npm11.log`(같은 폴더)
- BE는 바뀌지 않아 실행하지 않았다(이전 보고 acce829의 `./gradlew build` 결과가 그대로 유효하다).
- 로컬 실행 확인: API·화면 동작이 바뀌지 않아(구조 정리와 lock 메타데이터) HTTP 흐름 확인은 하지 않았다.
- 사용자 브라우저 검수 항목: 페이지 이동이나 요청 중 상단 진행 바가 이전처럼 보였다가 사라지는지.

## 6. 리뷰에서 볼 부분

- 필수 리뷰 대상 변경은 없다.
- 확인 요청 1: lock 재생성 절차가 지시와 다르다(3절). diff가 libc만인지 확인해 주면 좋다.
- 확인 요청 2: `useGlobalProgress.ts`에 `'use client'`가 그대로 남았다. 기존 Container 파일의 첫 줄을 rename으로 이어받은 것이다. 훅 파일 관례와 맞는지 확인해 주면 좋다.

## 7. 시간·대기·재호출

- PA3 호출은 22:20:22, hook 기록은 시작 22:20:40·성공 22:21:53이다(약 1분 13초, 도구 사용 27회).
- 재호출, 자동 수정, 보고 복구는 없었다.
- 대기: PA3 완료 전에 PL 응답이 한 번 끝나 pl step hook이 "step-result 블록 없음"으로 보완을 요구했다. 단계 기록 파일을 polling해 완료를 확인한 뒤 진행했다.
- lock 사전 검증(scratchpad)은 PA3 실행과 병렬로 했다. 소요 시간은 따로 재지 않았다.
