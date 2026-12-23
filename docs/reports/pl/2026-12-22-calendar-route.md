# PL 통합 보고: calendar-route (홈 `/` → 캘린더 `/calendar`)

- task: calendar-route, design: none
- 근거: CTO 제안 `docs/reports/cto/proposals/home-to-calendar-route/`(approved, applied, 문서 반영 98f84db)
- 통합 브랜치: `develop-calendar-route` (develop-ledger 98f84db에서 분기. ledger 통합이 아직 develop에 없어서 그 위에 쌓음)
- 검수할 브랜치: `develop-calendar-route` HEAD 288f447 (코드 최종 커밋은 병합 40d2664. 288f447은 다른 세션이 커밋한 문서 전용 커밋, 아래 6절)

## 1. 작업 분리

| 단위 | 담당 | 브랜치 | test-first | 사유 |
|---|---|---|---|---|
| FE 라우트·이름 변경(page 이동, redirects, 링크·이동, 이름, 테스트) | PA1 | develop-calendar-route-PA1 | integrated | 단일 화면 단위의 작은 작업(작업 흐름 6절 간소화). 인증·소유권·금액·마이그레이션 변경 없음 |

BE 변경 없음. `src/proxy.ts` 변경 없음(matcher `/((?!api|oauth2|login/oauth2|_next/static|_next/image|favicon.ico).*)`가 `/calendar`를 포함함을 PL이 확인).

## 2. PA1 결과와 TDD 검토

- hook 판정: `docs/reports/steps/pa/2026-12-22.md` ✅ 성공 11:57:40 (agent ae55645437526141f, task calendar-route)
- 커밋: `7b55ddc` test(red) → `567778b` 구현(green). 구현 커밋에 테스트 파일 변경 없음(테스트 보완 0회)

| 검토 항목 | 결과 |
|---|---|
| ① 실행 결과·실패 원인 | red: 7b55ddc 상태 `npm --prefix cashnest-frontend test` 종료 1, 17개 실패(새 기대값 `/calendar`·'캘린더'와 redirects 미구현). green: 567778b 종료 0, 55 files/551 |
| ② 테스트 커밋 구성 | 기존 테스트 8개 기대값 갱신 + `next.config.test.ts` 추가. 골격 없음 |
| ③ 수용 기준별 테스트 | redirects 307·대상: next.config.test. 링크·이동: calendar.test(toCalendarHref), savedToast(.view).test, LedgerCalendar.view.test(월 이동·날짜·오늘), LedgerSearch.view.test(뒤로 링크), MainHeader.view.test(메뉴·로고), useLoginForm/useSignupForm.test. 이름: LedgerCalendar.view.test(h1), MainHeader.view.test, LedgerSearch.view.test |
| ④ 영역 필수 대상 | 화면 동작·hook 이동 대상은 기존 테스트로 덮임 |
| ⑤ 계약 응답 형식 | API 변경 없음(해당 없음) |
| ⑥ 기대값 타당성 | 기대값이 proposal change 1)~6)의 문자열과 일치. 단언 삭제·완화 없음(문자열 치환만) |

PL diff 검토: 변경 19파일 +47/-35. 보호 경로 변경 없음(`git diff --name-only develop-calendar-route develop-calendar-route-PA1`에 docs/·.claude/·CLAUDE.md·cashnest-*/docs·BE 없음). 새·수정 주석은 한글(`next.config.ts` redirects 주석, `(main)/layout.tsx` 5행, `MainHeader.view.tsx` 4행).

## 3. 병합

- `git merge --no-ff develop-calendar-route-PA1` → 40d2664 (충돌 없음, AI 서명 없음). 병합 결과 트리는 567778b와 동일(`git diff --quiet 567778b 40d2664` 종료 0)
- PA 정상 종료: worktree `.claude/worktrees/agent-ae55645437526141f` 제거, 브랜치 `develop-calendar-route-PA1`(567778b)·하네스 브랜치 `worktree-agent-ae55645437526141f` 삭제. 원격 push 없음

## 4. 통합 검증 (PL, 메인 작업 폴더, 커밋 40d2664, 새 실행 11:58~11:59 KST)

| 명령 | 종료 | 결과 |
|---|---|---|
| `cd cashnest-frontend; npm test` | 0 | 55 files/551 passed. 로그 `C:\Users\EM_NB143\AppData\Local\Temp\claude\s\429506549747\scratchpad\cal-test.txt` |
| `BE_INTERNAL_URL=http://127.0.0.1:8081 npm run build` | 0 | 라우트 `/_not-found`·`/calendar`(ƒ)·`/ledgers`·`/login`·`/settings`·`/settings/categories/{expense,income}`·`/signup`. `/` page 없음(`src/app/page.tsx`, `src/app/(main)/page.tsx` 모두 없음), 충돌 없음(S6). 로그 `...\scratchpad\cal-build.txt` |

BE: 변경 없음. 빌드·테스트 실행하지 않음(코드 변경 없음).

## 5. 로컬 실행 확인 (12:00~12:01 KST)

- 환경: compose DB `cashnest-postgres`(healthy), BE `env -u OPENAI_API_KEY ./gradlew bootRun --args='--spring.profiles.active=local --server.port=8081'`(Flyway up to date, 24.3초 기동), FE 위 빌드 산출물 `BE_INTERNAL_URL=http://127.0.0.1:8081 npm run start -- -p 3001`. 사용자의 8080·3000에는 요청하지 않음. 스크립트 `C:\Users\EM_NB143\AppData\Local\Temp\claude\s\429506549747\scratchpad\cal-flow.sh`

| 흐름 | 결과 |
|---|---|
| 쿠키 없이 `/?month=2026-12&date=2026-12-03` | 307 Temporary Redirect, `location: /calendar?month=2026-12&date=2026-12-03` |
| 쿠키 없이 `/` 따라가기 | 2회 이동 후 200 `/login` (`/` →307 `/calendar` →307 `/login`) |
| 로그인(admin@cashnest.local, CSRF 포함) | 204 |
| 로그인 뒤 `/calendar?month=2026-12&date=2026-12-03` | 200, `<h1>캘린더</h1>`, 로고 `CashNest` href `/calendar`, 메뉴 `캘린더` href `/calendar`, '홈' 표기 0건 |
| 로그인 뒤 `/?month=…&date=…` | 307 → `/calendar?month=2026-12&date=2026-12-03`, 최종 200 |
| 검색 화면 `/ledgers` | 200, 뒤로 링크 `aria-label="캘린더로" href="/calendar"`, '홈으로' 0건 |
| 로그아웃 | 204 |
| 종료 | 내가 띄운 8081(pid 45652)·3001(pid 51080) 종료, 포트 닫힘 확인 |

사용자 브라우저 검수로 넘기는 항목: 메뉴·로고·검색 뒤로 버튼 클릭 이동, 오늘 버튼, 월 이동·날짜 선택 시 주소창이 `/calendar?…`로 바뀌는지, 로그인·회원가입 직후 `/calendar` 도착, 저장 토스트 '보기' 링크.

## 6. 진행 중 발생한 외부 커밋

병합(40d2664) 뒤 다른 세션이 같은 브랜치에 문서 전용 커밋 288f447(CTO 제안 source-comment-korean, be-swagger-javadoc-rule 반영: 보호 경로 문서·에이전트 정의)을 올렸다. PL이 만든 커밋이 아니며 코드 파일 변경이 없어 4·5절 검증은 코드 기준으로 유효하다. 새 규칙 `docs/ai-process/05-code-language.md` 규칙 4(고치는 주석만 한글)에 PA1의 주석 변경이 맞는 것을 확인했다.

## 7. Reviewer

호출하지 않음. 사유: 필수 리뷰 대상(인증·보안, 소유권, 마이그레이션, .claude 설정) 없음, 변경이 경로 문자열·표시 이름 치환과 redirects 한 줄로 작고(+47/-35), PL이 diff 전체를 검토했고 로컬 실행으로 동작을 확인함.

## 8. 시간·재호출 기록

| 항목 | 내용 |
|---|---|
| PL 시작 | 11:49 KST (통합 브랜치 생성) |
| PA1 | 11:50:15 시작 ~ 11:57:40 종료(hook 기록 기준). 구현·검증. 재호출 0, 구현 수정 0, 테스트 보완 0, 보고 복구 0 |
| PL 병합·통합 검증 | 11:58~11:59 |
| 로컬 실행 확인 | 12:00~12:01 |
| 하네스 | PA 대기 중 PL이 최종 응답 없이 멈춰 PL step hook이 보완을 요구함(보고 복구 1회, 이 보고가 복구 응답) |
| 전체 경과 | 약 11:49~12:03 |

## 9. 사용자 확인이 필요한 것

1. `develop-calendar-route`를 검수해 주실 수 있나요? 이 브랜치는 develop-ledger 위에 쌓여 있어서 develop 대비 diff에 ledger 변경도 같이 보입니다. develop-ledger를 먼저 develop에 병합할지, 이 브랜치를 develop-ledger에 합친 뒤 한 번에 develop에 병합할지 정해 주세요.
2. 손대지 않은 기존 영어 주석에 'Home calendar'라는 표기가 남아 있습니다(`LedgerCalendar.view.tsx`, `useLedgerCalendar.ts`). 05-code-language 규칙 4에 따라 이번에는 그대로 두었습니다. 지금 '캘린더'로 바꿀까요, 다음에 그 파일을 고칠 때 바꿀까요?
