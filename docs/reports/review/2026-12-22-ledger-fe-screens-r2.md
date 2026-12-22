# 재리뷰: ledger FE 화면 N1·N2 수정 (r2)

- 날짜: 2026-12-22
- task: ledger / design: ledger-calendar
- 대상: `develop-ledger` `e9a363a..dcd11e9` (65610c4 N1, dcd11e9 N2)
- 이전 보고서: `docs/reports/review/2026-12-22-ledger-fe-screens.md`
- 기준: `docs/reports/pm/2026-12-17-ledger.md` F11·P2·R30·V4·V6
- 범위: N1·N2 해소 여부와 수정 때문에 생긴 새 문제. 이전 보고서의 권장 R1~R7은 사용자 결정을 기다리고 있어 다시 다루지 않는다.

## 결론
N1·N2 모두 해소되었다. 필수 지적은 없다. 권장 1건(R8, 포커스 위치)을 새로 남긴다.

## 실행 증거
PL 통합 검증(dcd11e9, 10:52~10:53)을 그대로 쓴다. `npm test` 종료 0, 54 files / 550 tests. `BE_INTERNAL_URL=http://127.0.0.1:8081 npm run build` 종료 0. 검증한 상태와 리뷰 대상이 같고 환경 차이도 없어서 추가로 실행하지 않았다.

## 절차 확인
- 테스트 먼저: 40455d6(test) → 8248c31(impl), 0c615f9(test) → 3d2d3f5(impl). 구현 커밋은 테스트가 아닌 파일만 바꾼다(8248c31: `useLedgerPopup.ts`, 3d2d3f5: `LedgerSearch.view.tsx`, `LedgerSearchFilter.view.tsx`). 각 test 커밋에서 dcd11e9까지 해당 테스트 파일의 diff는 0이다.
- 기존 테스트: 수정·삭제 없음. 추가만 있다(새 describe 하나에 4건, `it` 3건).
- 변경 파일 5개. 모두 `cashnest-frontend/src/features/ledger/` 안이다. package·lock·설정·보호 경로 변경 없음.
- 커밋 메시지에 `Co-Authored-By`·`Generated with` 없음.

## N1: 해소
`useLedgerPopup.ts:61-66`: 값이 바뀐 상태에서 Esc가 아닌 방법으로 닫으려 하면, 카테고리 선택 단계에서는 `form.closePicker()` 뒤 `setConfirm('close')`를 한다. 닫기 확인 줄은 폼 단계에서만 그려지므로 이제 확인이 화면에 보인다.
- 닫기 버튼(`DialogClose`)과 바깥 누름은 모두 `LedgerFormDialog.view.tsx:38-39`의 `handleOpenChange` → `guardRef`(= `handleCloseAttempt`)를 지나므로 같은 분기를 탄다. 테스트는 '팝업 닫기'만 누르지만, 바깥 누름도 reason만 다르고 코드 경로는 같다.
- Esc: Esc 분기(57-60행)가 dirty 분기보다 앞에 있어서, 선택 단계에서는 확인 없이 한 번에 폼으로 돌아간다. 테스트 4번째 건으로 확인했다.
- 값이 바뀌지 않았으면 `false`를 돌려주어 바로 닫힌다. 테스트 3번째 건으로 확인했다.
- '계속 입력'을 누르면 값이 그대로 남는다. 테스트 2번째 건으로 확인했다.

## N2: 해소
`LedgerSearch.view.tsx:71-75`: 400(`filterErrors`가 있을 때)이면 결과 영역 맨 위에 `sm:hidden` `role="alert"` `aria-label="검색 조건 오류"` 문단을 그린다.
- 640px 미만에서는 보이고, 640px 이상에서는 `sm:hidden`이라 감춰진다. 데스크톱은 지금처럼 필터 패널에만 표시되어 겹치지 않는다. 400일 때는 결과 영역의 일반 alert(`!filterErrors` 조건)가 그려지지 않으므로 두 번 나오지도 않는다.
- 문구: `toFilterErrors`는 details가 비어 있으면 `message`를 `general`에 넣는다. 그래서 400이면 영역의 내용이 비지 않는다.
- 400이 아니면 `filterErrors`가 `undefined`이므로 영역이 없다. 테스트(403)로 확인했다.
- 모바일 메모 입력에 `maxLength={KEYWORD_MAX}`(50)를 넣었다. 상수는 export만 바꾸어 데스크톱 입력과 같은 값을 쓴다.

## 권장

### R8. 선택 단계에서 닫기 확인으로 돌아올 때 포커스가 '계속 입력'이 아니라 카테고리 행에 놓임 (R30, F11)
- 파일: `cashnest-frontend/src/features/ledger/components/LedgerFormPanel.view.tsx:82-87`(관련: 44행 `autoFocus`, `useLedgerPopup.ts:62-64`)
- 현상(코드를 읽고 판단했고 실행으로 재현하지는 않았다): N1 수정으로 단계 복귀와 확인 표시가 한 번의 커밋에서 같이 일어난다. 마운트 시점에 `ConfirmLine`의 '계속 입력'이 `autoFocus`를 받지만, 그 뒤에 도는 passive effect(`[inPicker]`)가 `categoryButton.current?.focus()`로 포커스를 카테고리 행으로 옮긴다. 폼 단계에서 닫으려 할 때(포커스가 '계속 입력')와 동작이 다르다. 확인 줄은 `role="alert"`라서 낭독은 되고 Esc로 확인을 취소할 수도 있으므로 기능 결함은 아니다.
- 수정: `[inPicker]` effect에서 `confirm !== 'none'`이면 카테고리 행으로 포커스를 옮기지 않는다. 테스트도 추가한다: 값 변경 → 선택 단계 → '팝업 닫기' → `document.activeElement`가 '계속 입력'.

## 정확성·보안·컨벤션
- 정확성: 위 내용대로 충족한다.
- 보안: 해당 없음. 새 입력 경로나 비밀값이 없다.
- 컨벤션: 로직은 hook에, 표시는 view에 있다. 테스트 이름은 기존 형식(영문, 근거 ID)을 따른다.
- design-match: ledger-calendar 채택안의 모바일 검색 결과 영역과 팝업 단계 흐름에 맞는다.
