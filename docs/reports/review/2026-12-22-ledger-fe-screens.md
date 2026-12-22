# ledger 2차 FE 화면 리뷰 (PA6~PA9)

- task: `ledger` / design: `ledger-calendar`(B안)
- 대상: `develop-ledger` `76e9f4a..e9a363a`(HEAD = e9a363a, 작업 트리는 PL 보고 1개만 추적 안 됨)
- 기준: PM `docs/reports/pm/2026-12-17-ledger.md` 2.6~2.10·2.11·2.12·2.15·7.1·9절, PL `docs/reports/pl/2026-12-22-ledger-2.md`, 계약 `docs/project/03-api-contract.md` §1·§3·§4·§5, FE `docs/`(structure, component, data, error, test), 채택안 `docs/artifacts/design/ledger-calendar/B.png`·`selection.json`
- 실행 증거: 다시 실행하지 않았다. PL 통합 검증(e9a363a, `npm test` 종료 0, 54 files/543. `BE_INTERNAL_URL=http://127.0.0.1:8081 npm run build` 종료 0)과 같은 커밋이라 재사용했다(작업 흐름 9절). `npm run build`는 지시대로 실행하지 않았다.

## 결론

**필수 2건, 권장 7건.** 아래 필수 2건을 고친 뒤 재검토를 받아야 한다. 둘 다 수용 기준(F11, V4)에 정한 상태가 특정 경로에서 화면에 보이지 않는 문제다.

## 필수

### N1. 선택 단계에서 닫기 버튼·바깥 누름 → 보이지 않는 닫기 확인 상태로 멈춤 (F11, R30)
- 파일: `cashnest-frontend/src/features/ledger/hooks/useLedgerPopup.ts:45-66`(표시: `LedgerFormPanelView.view.tsx:109-145`)
- 현상: 입력값을 바꾼 뒤 '변경 ›'으로 카테고리 선택 단계에 들어가 X('팝업 닫기')나 바깥을 누르면 `handleCloseAttempt`가 Esc가 아니라 단계 분기를 지나 `form.isDirty`에서 `setConfirm('close')`를 하고 `true`(닫지 않음)를 돌려준다. 확인 줄은 폼 단계(`inPicker`가 false일 때)에만 그려지므로 선택 단계에서는 아무것도 보이지 않고 X가 동작하지 않는 것처럼 보인다. 이 상태에서 Esc를 누르면 `confirm === 'close'` 분기에서 확인만 지우고 폼으로 돌아가지 않아, Esc를 한 번 더 눌러야 폼으로 간다.
- 근거: F11 "바뀐 값이 있는 상태로 닫으려 하면(닫기 버튼·'취소'·바깥 클릭·Esc·바텀시트 내림) 바로 닫지 않고 확인을 보인다", P2/R30 선택 단계 Esc = 폼으로 돌아가기.
- 수정: 선택 단계에서 Esc가 아닌 닫기 시도가 오고 값이 바뀌었으면 `form.closePicker()` 뒤 `setConfirm('close')`를 해 확인 줄이 보이게 한다(또는 선택 단계 안에도 확인 줄을 그린다). Vitest 추가: 값 변경 → 선택 단계 → '팝업 닫기' 클릭 → '입력한 내용이 사라집니다. 닫을까요?'가 보이고 팝업은 열려 있음. 현재 `LedgerFormDialog.view.test.tsx`의 close confirm 묶음(399~490행)에는 선택 단계에서의 닫기 시도가 없다.

### N2. 모바일에서 검색 400(details)이 화면에 전혀 보이지 않음 (V4, V6)
- 파일: `cashnest-frontend/src/features/ledger/components/LedgerSearch.view.tsx:33, 70-79`
- 현상: 400이면 `filterErrors`를 만들어 필터 패널에만 보이고, 결과 영역 alert는 `!filterErrors`일 때만 그린다. 640px 미만에서는 필터 패널(`aside`)이 `hidden sm:block`이고 시트는 '검색'을 누르면 닫힌다(`onDone`). 그래서 모바일에서 메모 입력칸에 51자를 넣고 검색하거나(모바일 입력칸에는 `maxLength`가 없다), 시트에서 시작일 > 종료일로 검색하면 결과 영역이 빈 채로 오류 문구가 어디에도 나오지 않는다.
- 근거: V4 "from > to(400 details)·keyword 51자 같은 상태를 화면에 보인다", V6 모바일 배치. `LedgerSearch.view.test.tsx` 246~284행은 데스크톱 패널만 단언한다.
- 수정(택1): (a) 모바일 결과 영역(`sm:hidden`)에도 400 이유 목록을 alert로 보인다, (b) `filterErrors`가 있으면 모바일 필터 시트를 열린 상태로 시작하고 메모 입력칸 아래에 keyword 이유를 보인다. Vitest로 모바일 표시를 단언한다(jsdom은 CSS를 적용하지 않으므로 '결과 영역에 dateRangeValid 이유가 있음' 같은 DOM 단언).

## 권장

| # | 파일:행 | 내용 | 수정 |
|---|---|---|---|
| R1 | `cashnest-frontend/src/features/category/hooks/useCategoryDelete.ts:36-40` | `ledger-count` 조회 실패(예: 다른 탭에서 지워진 카테고리 404 `CATEGORY_NOT_FOUND`)는 공통 처리기로만 가고 `count`가 `undefined`로 남아 창이 '거래 건수를 확인하는 중입니다.'에서 멈춘다(다시 시도 수단 없음). | 404면 message 표시 + `router.refresh()` + 창 닫기, 그 밖의 실패는 message와 다시 시도 버튼. 테스트 1건 |
| R2 | `cashnest-frontend/src/features/ledger/components/SavedToast.view.tsx:43-50`, `LedgerMonthHead.view.tsx:42-49` | 토스트 문구가 '12월 20일에 저장했습니다'와 링크 '보기' 사이에 기획 문구의 ' · '가 없다(F6 리터럴 '12월 20일에 저장했습니다 · 보기'). 모바일 월 합계 한 줄도 H11의 '수입 +…원 · 지출 -…원'과 달리 구분점 없이 간격만 둔다. 의미 차이는 없고 표시 차이다. | 구분점 ' · '를 넣거나(`aria-hidden` 가능), 사용자 검수 항목에 '구분점 생략'으로 올린다 |
| R3 | `cashnest-frontend/src/features/ledger/components/LedgerSearchTagFilter.view.tsx:87-118` | 검색 화면 태그 콤보박스는 ↑↓로 활성 항목을 바꾸지만 option에 `id`가 없고 input에 `aria-activedescendant`가 없어 스크린 리더에 활성 항목이 전달되지 않는다(폼의 `TagChipInput`은 갖춤). `onBlur` 닫기도 없다. | `TagChipInput`과 같게 option id·`aria-activedescendant`·blur 닫기 추가 |
| R4 | `cashnest-frontend/src/features/ledger/components/LedgerMonthGrid.view.test.tsx:60`, `cashnest-frontend/src/features/ledger/lib/calendarText.test.ts:62` | 테스트 설명문 'a day with transactions'·'a day without transactions'는 거래 도메인 뜻의 `transaction`이라 K11 검색 기준(거래 도메인 의미 0건)에 걸린다. 식별자는 아니어서 동작 영향은 없다. | 'ledgers'로 바꾼다 |
| R5 | `cashnest-frontend/src/features/ledger/components/TagChipInput.view.tsx:166`, `LedgerDayList.view.tsx:55, 77-80`, `LedgerBottomPanel.view.tsx:44`, `app/(main)/error.tsx:11` | 계약·기획에 없는 새 문구 중 PL 보고에 없는 것: '같은 이름 태그가 있어 새로 만들 수 없습니다'(PA6), '이 날은 거래가 없습니다.'·'{N}건 중 {M}건 표시 중'·'더 보기'·'거래 목록 펼치기/접기'·홈 error '화면을 불러오지 못했습니다.'(PA7). PL 보고 `2026-12-22-ledger-2.md`에는 PA7 절(판단: 하단 패널 268px/80dvh·끌기 40px 기준, 월 이동 push, 토스트 위치·5초, 더 보기 방식)이 아직 없다. | PL 보고에 PA7 절과 새 문구를 사용자 검수 항목으로 추가(코드 수정 아님) |
| R6 | `cashnest-frontend/src/features/ledger/api/ledgerDay.api.ts:1-12` | 함수 하나짜리 브라우저 API 파일을 `ledger.api.ts` 옆에 따로 두었다. 이름 규칙(`xxx.api.ts`)·위치(`features/ledger/api`) 위반은 아니고, PA7 소유 범위(ledger.api.ts 수정 금지) 때문에 생긴 분리다. | 다음 ledger 작업에서 `ledger.api.ts`로 합친다(지금 필수 아님) |
| R7 | `cashnest-frontend/src/features/ledger/components/LedgerFormDialog.view.test.tsx:17`, `LedgerSearch.view.test.tsx:15` | ledger 테스트가 `vi.mock('@/features/category/api/category.api', ...)` 경로 문자열을 가진다. import가 아니라 P5 위반은 아니라고 본다(선택 단계를 실제로 렌더하는 통합 테스트에 필요한 목). 다만 P5 grep(`features/category`)에 걸리므로 판정 기준이 흔들린다. | PL 보고에 'P5 grep은 테스트의 vi.mock 경로 제외'를 명시. 대안(CategoryPickerView 자체를 목)은 선택 단계 통합 단언을 잃으므로 권하지 않는다 |

## 중점 확인 결과

### 1. 문구 리터럴과 R16
- Q15: `lib/ledgerConfirm.ts`에 두 확인 문구 상수 한 곳. `ledgerConfirm.test.ts`가 객체 전체를, `LedgerFormDialog.view.test.tsx` 422·552행 등이 화면 리터럴을 단언한다. 일치.
- Q16: 탭 이름은 `거래 ${count}건을 다른 카테고리로 옮기고 삭제`·`거래 ${count}건도 함께 삭제`(계약 문구, 시안의 짧은 이름 미사용), 실행 버튼 '옮기고 삭제'·'거래 30건과 함께 삭제', 경고 박스는 `tab === 'DELETE' && confirming`일 때만, 최종 '삭제'·'돌아가기'. `CategoryDeleteDialog.view.test.tsx` 32~34·136~181행 리터럴 단언. 0건 확인 "'쇼핑' 카테고리를 삭제할까요?", 안내 문구는 계약 그대로. 0건 보조 문구 '삭제한 카테고리는 되돌릴 수 없습니다.'는 옛 `CategoryDeleteConfirm`에 있던 문구라 새 문구가 아니다.
- 계약 검증 문구: 거래 폼 검증은 PA5 검증 함수 재사용, 태그 문구 T1과 같음. 검색 400은 BE reason을 그대로 표시.
- 토스트: R2 참고(구분점 외 일치, `savedToast.test.ts`·`SavedToast.view.test.tsx` 리터럴 단언).
- 시안 문구를 계약보다 앞세운 곳은 찾지 못했다.

### 2. 접근성
- 알약 토글(R26): `role="radiogroup"` + `role="radio"` `aria-checked`, roving tabindex, 화살표로 전환. 충족.
- 태그 콤보박스(R25): `role="combobox"`·`aria-expanded`·`aria-controls`·`aria-activedescendant`, listbox/option, ↑↓·Enter·Esc, Esc는 목록이 열렸을 때만 `stopPropagation`(팝업 유지), IME 조합 중 Enter 무시, 칩 × `'{tag} 태그 삭제'`. 충족(검색 화면 쪽은 R3).
- 단계 전환(R30): 선택 단계 진입 시 제목(`tabIndex -1`)으로, 복귀 시 카테고리 행으로 포커스, Esc → 폼. 닫기 시도 경로 결함은 N1.
- 모바일 점(R32): 날짜 칸 버튼 안 `sr-only` 날짜 + 모바일 '수입 있음, 지출 있음'(데스크톱은 금액), 점은 `aria-hidden`, 범례 '수입·지출'(`sm:hidden`). 충족.
- 하단 패널(R24): '거래 목록 펼치기/접기' 버튼 + `aria-expanded`, 끌기는 pointer 이벤트(라이브러리 없음). FAB '거래 등록'. 충족.
- 토스트: 항상 마운트된 `role="status"` `aria-live="polite"`, 5초 뒤 사라짐·닫기 버튼. 충족.
- 분할 탭: `tablist`/`tab`(`aria-selected`, `aria-controls`)/`tabpanel`, 좌우 화살표. 충족.

### 3. 구조 규칙
- view·logic 분리: 브라우저 API 호출은 모두 훅(`useCategoryPicker`, `useCategoryDelete`, `useDayLedgers`, `useTagInput`, `useLedgerForm`/`useLedgerDelete`), 단계·확인·닫기 판정은 `useLedgerPopup`, 달력 URL은 `useLedgerCalendar`, 검색 입력은 `useLedgerSearchFilter`. 상태 없는 계산은 `lib/`(`calendarText`, `ledgerFormat`, `savedToast`, `calendar`). 충족.
- Server/Client: page 3개는 서버 컴포넌트로 조회·조립만, `'use client'`는 상호작용 view에만. `today`는 서버에서 계산해 넘김(H3·R31).
- P5: `features/ledger` → `features/category`는 `CategoryPicker.view`(LedgerFormPanel)·`CategoryIcon.view`(LedgerCategoryIcon)만 import. 테스트 vi.mock 경로는 R7. `features/category`의 다른 도메인 import 0건, `features/user`의 다른 도메인 import 0건.
- `MainHeader.view.tsx`의 `features/user` 위치: 회원 이메일·로그아웃(같은 도메인 `LogoutButtonView`)을 그리고 메뉴는 `Link` 두 개뿐이라 다른 도메인 import가 없다. `shared/`는 도메인을 몰라야 하고 `app/`은 조립만 하므로 현재 위치가 규칙에 맞다. 공통 메뉴 본 디자인(dashboard topic)에서 다시 정할 대상.
- `ledgerDay.api.ts`: R6.
- S3: `package.json`·lock, `src/shared/` 변경 0줄(`git diff --stat`). S2: 새 호출은 `GET /api/categories?type=`, `GET /api/ledgers?from&to&size=100&page`, `GET /api/tags?keyword=`로 모두 계약 안. daily-summary는 `yearMonth`만. S6: 251705b 한 커밋에서 `app/page.tsx` 삭제와 `app/(main)/page.tsx` 추가, 현재 `app/page.tsx` 없음.

### 4. 정확성
- 홈 요약 줄·점: `getDayMarks(calendar.items, date)`의 income·expense·count로 그린다(목록 합 아님, 계약 §4 61행). 항목 없으면 '지출 0원 · 0건', 점 없음.
- `parseCalendarQuery`(Q11): month 형식·범위 오류, date만 있음, date 형식 오류·month 밖 → 처음 진입(이번 달·오늘). month만 있으면 이번 달이면 오늘, 아니면 1일.
- 월 이동 `router.push`, 날짜 선택 `router.replace(…, { scroll: false })`, '오늘' `push('/')`, 범위 끝 버튼 비활성.
- 100건 초과: 서버 page 0(size 100) + '더 보기'로 브라우저가 다음 page. 날짜·저장/삭제(`listVersion`)가 바뀌면 추가 페이지 폐기, 늦은 응답 무시.
- 검색 URL ↔ 조건: `URLSearchParams`로 `%`·`_`는 인코딩만, page는 URL 0 기준·화면 1 기준, '검색'은 page 0으로 push, '초기화'는 `/ledgers`.
- 400 details: 데스크톱 패널 표시는 맞음, 모바일 누락은 N2.
- 404: `LEDGER_NOT_FOUND`(수정·삭제) → 알림 + refresh + 닫기. `CATEGORY_NOT_FOUND`·`LEDGER_CATEGORY_TYPE_MISMATCH` → 폼 안내 + 카테고리 비움 + refresh. 계약대로.
- 삭제 흐름: 409 `CATEGORY_IN_USE`·404 `CATEGORY_MOVE_TARGET_NOT_FOUND` → message + refresh + 건수부터 재시작, 그 밖의 409·404 → message + refresh. 성공 시 refresh 후 닫기. 건수 조회 실패는 R1.

### 5. 테스트 순서
- PA9 5062751(test) → 929ed80, PA6 5244c02 → 2126bd9(test 보완) → eb99797, PA8 ea7431c → 4c37b62, PA7 091c72a → 251705b. 각 test 커밋과 구현 커밋 사이 테스트 파일 diff 0줄.
- 2126bd9: category API import를 `vi.hoisted` 목으로 바꾸고, 초기 포커스 대기 단언(`waitFor(... amountInput())`)을 추가했다. 기대값 삭제·완화 없음. 약화 아님.
- PA9에서 `CategoryManage.view.test`에서 지운 '확인 전 DELETE 없음'·'취소'·'확인 후 DELETE'·409 LAST_IN_TYPE·409 IN_USE·공통 처리기 테스트는 `CategoryDeleteDialog.view.test.tsx` 51~77·192~248행으로 옮겨졌다.

### 6. 'transaction' 단어
- K11 기준으로는 해당한다(R4, 권장). 식별자가 아닌 영어 설명문이라 동작 영향은 없다.

### 7. 커밋·보호 경로
- 범위 커밋 메시지에 `Co-Authored-By`·`Generated with` 없음.
- `docs/project/`, `cashnest-frontend/docs/`, `cashnest-backend/`, `.claude/`, `CLAUDE.md` 변경 0줄.

## 디자인 일치 (B안)
- 홈: 데스크톱 월 격자 + 월 합계 3칸 + 아래 카드 3열·점선 '거래 추가', 헤더 '검색'·'＋ 거래 등록'. 모바일 점 + 하단 패널 + FAB. 팝업: 2열(기본/추가 정보), 알약 토글, 유형 색 금액 카드, 카테고리 행 '변경 ›', '선택한 날짜' 표시, 칩 태그 입력, 모바일 '추가 정보' 접이식, 인라인 삭제 확인 줄. 선택 단계 라디오 목록 + '＋ 새 카테고리 등록'. 검색: 왼쪽 필터 패널·날짜별 묶음·페이지 번호, 모바일 메모 입력 + '필터'. 삭제 창: 분할 탭(계약 문구, Q16).
- 시안과 다른 점은 PL이 보고한 것(카테고리 네이티브 select, 모바일 푸터 '취소' 등)과 R2·R5 정도이며 레이아웃·정보 위계는 채택안과 같다. 판정 pass.

## 보안
- `dangerouslySetInnerHTML`·`localStorage`·`console`·`window.location` 추가 없음, 사용자 입력은 모두 React 텍스트로 출력. 회원 id를 요청에 넣는 곳 없음(쿠키 인증, CSRF는 기존 `api` 클라이언트). 토스트 링크 href는 저장 응답의 `ledgerDate`로 만든 같은 출처 경로. 문제 없음.
