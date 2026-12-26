# dashboard-fix 2차 리뷰 (CTO 제안 9건 적용, 진행 바 훅·view 분리, lock libc 복원)

- task: `dashboard-fix`
- 리뷰 대상: `develop-dashboard-fix` ed20bfeec91c477edee350824e1e72efe2fa0593
  - 병합 판단 범위는 develop 6dc138f..ed20bfe 전체다.
  - 새로 본 범위는 9ad93f5..ed20bfe다. effd320까지는 `docs/reports/review/2026-12-26-dashboard-fix.md`에서 통과했다.
- 시작과 종료 때 확인했다.
  - `git rev-parse develop-dashboard-fix`가 지시서 커밋 ed20bfe와 같았다.
  - `git status --porcelain`은 비어 있었다.
- 기준
  - `docs/reports/cto/proposals/<id>/proposal.json`·`decision.json`(승인된 change)
  - `.claude/docs/ai-process/04-cto-approval.md` 2절
  - `cashnest-frontend/docs/component/02-view-logic.md`, `component/01-server-client.md`, `structure/02-naming.md`, `data/03-global-progress.md`
  - `.claude/docs/ai-process/05-code-language.md`

## 결론

필수 지적은 0건, 권장 지적은 2건이다. 병합할 수 있다.

## 검증 증거

- FE 테스트·빌드는 PL 결과를 그대로 쓴다.
  - PL은 04be009와 같은 내용의 작업 트리에서 `npm ci`, `npm test`(79파일 694건), build를 실행했고 모두 종료 0이었다.
  - ed20bfe는 그 위에 PL 보고서 1파일만 더한다. 그래서 코드 상태가 같다.
- BE는 바뀌지 않았다.
- hook 확인 사례는 필수 리뷰 대상이라 CTO 스크립트로 현재 hook에 다시 실행했다. 쓰는 위치는 scratchpad뿐이다.
  - 서명 hook: `node .../scratchpad/sig/run.js .claude/hooks/guard-commit-signature.js`. 67건 모두 기대값과 같았다(fail=0). 실행 시간은 50~53ms다.
  - step-common: `node .../scratchpad/step/run.js .claude/hooks/steps/cto.js harness.config.json`. R1~R4와 F1~F3이 제안의 기대와 같았다.
    - R1·R2 제목에는 `(재실행)`이 붙었다.
    - R3(문자열 "true")·R4에는 붙지 않았다.
    - F1은 기록에 실패했지만 decision block을 반환했고 stderr에 한 줄을 썼다(종료 0).
  - design: `node .../scratchpad/design/run.js .claude/hooks/steps/design.js harness.config.json`. D1~D4와 회귀 G1·G2가 기대와 같았다.
    - D2 메시지는 "(Windows·macOS 기본 위치 또는 DESIGN_BROWSER)"다.
    - D5(Windows)는 이 PC에서 실행할 수 없다. 그래서 verifying 상태가 맞다.

## 1. CTO 제안 적용 (39b42b9, 9311c1a)

### 승인 change와의 일치

| 제안 | 결정 | 적용 확인 |
|---|---|---|
| commit-signature-guard-quoted-values-r3 | approved | hook 파일 전체가 change의 코드 블록과 같다(`diff` 결과 0줄). CLAUDE.md, ai-feedback(세 곳), pa.md 32행, pl.md 18행, docs/README.md의 문장도 '바꾼 뒤'와 같다 |
| commit-signature-guard-quoted-values-r2 | rejected(r3로 대체) | 적용하지 않았다. result는 resolved다 |
| step-feedback-lost-changes-reapply | approved | step-common.js (a)(b)(c)와 03-step-feedback.md (d)(e)(f)가 change와 같다. 원 4건(step-log-replay-mark 등)의 폴더도 함께 기록했다 |
| design-capture-macos-browser | approved | design.js (a)(b), ai-process/README.md 52행이 change와 같다. `os`·`path` import가 있다. result.json은 없다(verifying) |
| pa-no-shell-file-edit | approved | pa.md의 1문장 교체와 1문장 추가가 change와 같다 |
| cto-applied-commit-together | approved | 04-cto-approval.md 2절에 1항목을 넣은 내용이 change와 같다 |
| fe-lockfile-npm-version (문서) | approved | 01-stack-and-structure.md 58행이 change와 같다 |
| fe-skeleton-motion-doc-sync | approved | 01-server-fetch.md '움직임' 항목이 change와 같다 |
| fe-skeleton-region-doc | approved | '접근성' 항목, ✅ 예시 교체, ❌ 예시 추가가 change와 같다 |
| fe-progress-bar-naming (문서) | approved | 03-global-progress.md 44행 주석이 change와 같다 |

### hook 동작

- guard-commit-signature.js
  - 판정은 두 조건을 모두 볼 때 차단한다.
    - `WRITES_MESSAGE`: 커밋·병합·PR 명령인가
    - `hasAiSignature`: 문구 `generated with [claude code`가 있거나, Co-Authored-By 값에 단어 claude·anthropic이 있는가
  - 사람 서명(H1~H12)은 통과하고 AI 서명(A1~A8)은 차단한다.
  - `\b` 경계라서 "Philanthropic"(M4)은 통과한다. 의도한 동작이다.
  - 정규식에 지수 백트래킹 위험이 없다.
    - `VALUE`의 네 분기는 첫 글자(`\`, `"`, `'`, 그 밖)로 서로 겹치지 않는다.
    - `-c\s` 분기와 `-(?!c\s)` 분기도 서로 겹치지 않는다.
    - `[\w-]+`에는 `=`가 없어서 `=VALUE`와 나뉘는 위치가 하나뿐이다.
    - `CO_AUTHOR`는 선형이다.
    - 성능 사례 T11~T15가 53ms 안에 끝났다.
  - 알려진 오탐·미탐(Claude Monet, Copilot, ClaudeBot, Signed-off-by: Claude)은 주석에 적혀 있다.
- step-common.js
  - `replay === true`만 표시하므로 실제 SubagentStop 입력에는 영향이 없다.
  - try/catch는 보완 요구 기록 경로에만 있다. 정상 판정 기록이 실패하면 기존 runStep의 hook 오류 경로로 간다(F3).
- design.js
  - `DESIGN_BROWSER`가 있으면 그 경로만 본다. 경로가 없으면 보완 요구로 이어진다(D2).
  - 캡처 인자는 바뀌지 않았다.

## 2. ProgressBarContainer 분리 (0d37055, 병합 0486eb2)

- 제안 코드 1~5항과 같다.
  - `useGlobalProgress.ts`는 원래 본문을 옮겼고 `boolean`을 반환한다. TSDoc에 "한 번만 부른다"가 있다.
  - `GlobalProgressBar.view.tsx`는 훅 값을 `ProgressBarView`에 넘긴다.
  - `layout.tsx`의 import와 사용처를 바꿨다.
  - 테스트는 rename했고 단언은 그대로다.
- `ProgressBarContainer`는 `docs/reports` 밖에서 0건이다(`git grep`, 저장소 전체).
- view가 훅을 불러 값을 쓰는 형태는 `02-view-logic.md` 규칙 1과 같다. 이름 `GlobalProgressBarView`·`*.view.tsx`는 `02-naming.md`를 따른다.
- PL 확인 요청 ② `'use client'`: 관례에 맞다.
  - `src` 아래 훅 파일 21개가 모두 첫 줄에 `'use client'`를 둔다(`useRequest.ts`, `useAppRouter.ts`, `useProgressVisibility.ts` 등).
  - 이 훅은 `useOptimistic`·`useEffect`·`useSyncExternalStore`를 써서 브라우저에서만 동작한다.
  - 지금은 `'use client'`가 있는 view에서만 import하므로 지시어가 꼭 필요하지는 않다. 다만 Server Component가 잘못 import하는 것을 경계에서 드러내 준다. 그래서 남겨 두는 것이 맞다.

## 3. package-lock.json libc 복원 (04be009)

- PL 확인 요청 ①
  - diff가 libc만 더한 것이 맞다.
  - 9ad93f5..ed20bfe의 lock diff는 102줄이고 모두 추가다.
    - 내용은 `"libc": [` 34줄, `],` 34줄, `"glibc"` 22줄, `"musl"` 12줄이다.
    - 삭제 줄과 버전·integrity·resolved 변경은 없다.
  - libc 개수는 3a83547^ 34 → 3a83547 0 → 04be009^ 0 → ed20bfe 34다. npm 10이 지웠던 34곳이 그대로 돌아왔다.
  - package.json은 바뀌지 않았다.
- 절차가 지시와 다르다. PL은 3a83547^의 lock을 복원한 뒤 npm 11을 실행했다.
  - 지시의 판정 기준은 "libc 34곳 추가뿐, 버전·integrity 변경 없음"이다. 결과가 이 기준을 충족한다.
  - lock 내용은 npm이 만들었고 손으로 고치지 않았다.
  - 그래서 결과물에는 문제가 없다. 다만 지시서의 명령만으로는 복원되지 않는다는 사실이 문서에 없다. 권장 R1에 적었다.

## 4. 코드 언어

- 새 주석·TSDoc·hook 메시지는 한글이고, 식별자는 영어다. `05-code-language.md`에 맞다.
- 범위 안 커밋 메시지에 `Co-Authored-By`·`Generated with`가 없다.

## 지적

### 필수

없음.

### 권장

**R1. lock 문서에 "이미 지워진 libc는 npm 11이 다시 채우지 않는다"는 내용이 없다**
- 위치: `cashnest-frontend/docs/01-stack-and-structure.md:58`
- 현재 문장은 "npm 11로 실행한다"뿐이다.
- PL이 확인한 사실은 다르다. libc가 이미 빠진 lock에 `npm@11 install --package-lock-only`를 실행해도 아무것도 바뀌지 않았다(PL 보고 3절).
- 다음에 같은 일이 생기면 제안 change의 명령만으로는 복구할 수 없다.
- 수정안: CTO 제안으로 한 문장을 더한다. 예: "npm 10이 이미 libc를 지운 lock은 npm 11이 다시 채우지 않는다. libc가 있던 마지막 lock을 복원한 뒤 npm 11로 install한다."
- 보호 경로라 CTO가 맡는다.

**R2. 적용 커밋과 result.json 커밋이 나뉘었다**
- 위치: 커밋 39b42b9, 9311c1a(`.claude/docs/ai-process/04-cto-approval.md:30` 규칙 기준)
- 이번에 승인된 cto-applied-commit-together는 대상 파일 변경과 제안 폴더(`proposal.json`·`decision.json`·`result.json`)를 같은 커밋으로 남기라고 정한다.
- 그런데 대상 파일과 proposal·decision은 39b42b9에 있고, result.json 9건은 9311c1a에 따로 있다.
- 규칙이 같은 커밋에서 처음 생겼으므로 이번은 경과 조치로 볼 수 있다. 코드에는 영향이 없다.
- 수정안
  - 다음 적용부터는 cto 단계 hook이 result.json을 쓴 뒤에 한 번에 커밋한다.
  - 이미 만든 커밋은 고치지 않는다.

### 참고(지적 아님)

- design-capture-macos-browser는 result.json이 없는 verifying 상태다.
  - 04-cto-approval.md 2절에 따르면 승인은 applied가 기록될 때까지 열려 있다.
  - 다음 Windows 세션에서 D1을 실행하고 결과를 기록하면 된다.
  - macOS 경로(D1·D3·D4)는 이번 재실행에서 동작을 확인했다.
- 사용자 브라우저 검수 항목(PL 보고 5절): 페이지를 이동하거나 요청하는 동안 상단 진행 바가 이전처럼 보였다가 사라지는지 본다.
