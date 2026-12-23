# 리뷰: FE 영어 주석 일괄 한글화 (comment-ko-fe)

- 날짜: 2026-12-23
- task: comment-ko-fe / design: none
- 대상: `develop-comment-ko-fe` `e36f8d5..1b606be` (PA1 42d18c1 ledger components, PA2 416a724 ledger api·hooks·lib·schemas·types, PA3 8d11cc7 app·shared·category·user, 병합 커밋 3개)
- 기준: `docs/ai-process/05-code-language.md` 규칙 1·2·3·4, CTO 제안 comment-korean-bulk-convert(승인됨)

## 결론
필수 지적은 없다. 주석 말고 바뀐 줄이 없고, 변환하지 않아야 하는 대상은 그대로 있으며, 번역에서 뜻이 바뀐 곳도 찾지 못했다. 권장 1건(R1, `element` 표기)만 남긴다. 용어가 조금씩 다른 곳은 참고로만 적는다.

## 실행 증거
PL이 HEAD 1b606be, 메인 작업 폴더에서 새로 실행한 결과를 그대로 쓴다. `npm test` 종료 0(Test Files 55 passed, Tests 551 passed, test.log에서 확인). `BE_INTERNAL_URL=http://127.0.0.1:8081 npm run build` 종료 0(build.log 끝의 라우트 표 확인). 검증한 상태와 리뷰 대상이 같고 환경 차이도 없어서 빌드·테스트는 다시 실행하지 않았다. 아래 조회 명령만 직접 실행했다(읽기 전용).

## 1. 주석 외 줄 변경 없음: 확인
- `git diff --name-only e36f8d5 HEAD`: 70개 파일 모두 `cashnest-frontend/src/` 안이다. 그 밖의 경로, package·lock·설정 변경은 없다.
- `git diff -U0 e36f8d5 HEAD`의 +/- 줄 중 `//`, `/*`, 줄 앞 `*`가 없는 줄: 0건(직접 재확인).
- PL 스크립트 결과(`verify-out.txt`): files=70, codeChanged=0. 모든 파일이 SAME이다.
- 스크립트 타당성: TypeScript scanner(`getLeading/TrailingCommentRanges`)로 주석 범위를 구하므로 문자열·정규식·템플릿 리터럴 안의 `//`를 주석으로 잘못 보지 않는다. JSX `{/* */}`는 닫는 `}` 토큰의 leading comment로 잡힌다. 주석만 있던 줄은 양쪽에서 빼고, 줄 끝 공백만 정규화하며 들여쓰기는 비교 대상으로 남긴다. 주석 처리돼 있던 코드가 지워지거나 코드가 주석이 되면 차이로 드러난다. 약점은 내용이 `{}`뿐인 줄을 모두 지운다는 점인데, 위의 `-U0` 줄 검사(0건)가 그 경우를 함께 막으므로 두 증거를 합치면 결론은 믿을 만하다. 수정할 필요는 없다.
- 커밋 메시지에 `Co-Authored-By`·`Generated with`가 없다.

## 2. 변환 제외 규칙: 준수
- 테스트 이름: diff의 +/- 줄에 `describe`·`it`·`test(`가 하나도 없다. 테스트 파일에서 바뀐 것은 설명 주석과 `expect(...)` 줄의 끝 주석뿐이고, 코드 부분은 그대로다(스크립트 SAME).
- 문자열 리터럴: 위 1번 근거대로 바뀐 것이 없다(`throw new Error(\`BE request failed: ...\`)` 같은 개발자용 메시지도 그대로다).
- 도구 지시 주석: `useCategoryDelete.ts:44` `// eslint-disable-next-line react-hooks/exhaustive-deps`는 바뀌지 않았고, 이 규칙이 적용되는 줄(`}, [categoryId]);`) 바로 위에 그대로 있다. `src/`에서 `@ts-expect-error`·`@ts-ignore`는 쓰지 않는다.
- 생성 파일: `shared/ui/`의 `button.tsx`·`input.tsx`·`label.tsx`는 diff에 없다(원래 주석도 없다). `dialog.tsx`에서는 우리가 덧붙인 variant 설명 한 줄(42행)만 변환했다. 규칙 4 예시와 같다.

## 3. 번역 정확성: 문제 없음
240줄의 이전·이후 주석을 모두 맞대 보았다.
- 인증·CSRF·보안 관련: `proxy.ts`의 3줄(쿠키 삭제용 Set-Cookie 전달, 1) 이번 render용으로 요청 쿠키 교체, 2) 브라우저용으로 Set-Cookie를 속성까지 그대로 전달), `shared/api/client.ts`("토큰 재발급에 쓰는, interceptor가 없는 인스턴스"), `auth.api.ts`("204, 토큰은 Set-Cookie로 저장된다") 모두 원문과 뜻이 같다. "속성까지 그대로"처럼 동작을 좌우하는 말도 빠지지 않았다.
- 뜻이 미묘한 문장도 정확하다. 예: `useCategoryPicker.ts`(strict mode에서 플래그를 두면 응답이 버려지는 이유), `LedgerFormFields.view.tsx`(R28, 렌더링 중에 펼쳐 오류를 가리는 프레임이 없게 함), `calendarText.ts`(지출은 둘 다 0이어도 표시), `ledgerSearch.ts`(%와 _는 url 인코딩만), `useTagInput.ts`(조회가 실패해도 생성을 막지 않음).
- 줄이거나 덧붙인 곳: 찾지 못했다. 늘어난 말("Enter/Space/클릭으로만 선택한다"의 "만", "일반 요소로 바꿔")은 원문 맥락에서 이미 뜻하는 내용이다(`CategoryDeleteDialog.view.test.tsx:18`은 실제로 `vi.mock`으로 dialog 부품을 일반 요소로 바꾼다).
- 기술 용어: refresh·Set-Cookie·interceptor·render·signal·debounce·IME·DST·WCAG·aria-checked·combobox·variant·history·reset key 등은 영어 그대로 두었다. 규칙 2의 금지 예처럼 억지로 우리말로 바꾼 곳은 없다. 식별자를 한글로 바꾼 곳도 없다(코드 SAME).
- 주석 안의 식별자에 백틱을 새로 붙인 곳(`yearMonth`, `router.refresh()`, `validateLedgerForm`, `details`, `onOpenChange(false)`)은 규칙 2의 TSDoc 백틱 기준에 맞고 뜻은 바뀌지 않는다.

## 4. 잔존 영어 주석: 영어 문장 주석 없음
`src/` 전체(`.ts`·`.tsx`·`.css`)에서 한글이 없는 주석 줄을 다시 찾았다. 결과는 PL 확인과 같다.
- 코드 값만 있는 주석: `// 204`(category.api.ts:43, ledger.api.ts:16), `// #RRGGBB`, `// YYYY-MM`, `// YYYY-MM-DD`, `// ISO-8601 UTC`, `// features/ledger`, `// error.tsx`, `// BE: @Max`, `// BE: @Size(max = 200)`, `// BE: @Size(max = 30)`. 형식·경로·어노테이션 값이라 규칙 2의 "코드 값"에 해당한다. 지적하지 않는다.
- 도구 지시 주석 1줄(위 2번).
- `tag.schema.ts:3-5`의 `// BE: tags @Size(max = 10)`, `// BE: element @Size(max = 20)`, `// BE: element @Pattern`: 문장이 아니라 BE 제약을 적은 짧은 표기라 규칙 4가 지적하라는 "영어 문장 주석"에는 해당하지 않는다. 다만 `tags`는 필드 이름이지만 `element`는 식별자도 굳은 기술 용어도 아닌 일반 영어 낱말이고, 혼자 보면 무엇의 요소인지 알기 어렵다. 그래서 권장 R1로 남긴다(필수 아님).
- `globals.css:123`의 `* {`는 선택자이고 주석이 아니다.

## 지적
### 필수
없음.

### 권장
- R1 `cashnest-frontend/src/features/ledger/schemas/tag.schema.ts:4-5`: `// BE: element @Size(max = 20)`, `// BE: element @Pattern`의 `element`는 규칙 2에서 영어로 남겨도 되는 대상(식별자·기술 용어·코드 값)이 아니고, 무엇의 요소인지도 드러나지 않는다. 수정 예: `// BE: tags 각 요소에 @Size(max = 20)`, `// BE: tags 각 요소에 @Pattern`. 주석만 바꾸는 것이라 이번 변환 커밋에 덧붙여도 규칙 4에 맞는다. 그대로 두어도 기능·규칙 위반은 없다.

### 참고(지적 아님)
PA별로 나눠 번역해서 생긴 작은 차이다. 뜻은 모두 맞으니 이번에 고칠 필요는 없다. 해당 파일을 다음에 고칠 때 맞추면 된다.
- 같은 대상을 다르게 부른 곳: "바텀 시트"(LedgerFormDialog·LedgerSearchFilter) / "하단 시트"(dialog.tsx), "손잡이"(LedgerBottomPanel) / "핸들"(useBottomPanel), "ledger 도메인"(LedgerCategoryIcon) / "거래 도메인"(ledger.types), "다이얼로그"(ledger) / "dialog"(category).
- 끝의 요구사항 번호 앞 띄어쓰기: PA2 파일은 `... (H1)`처럼 띄우고, PA1·PA3 파일은 `...(H1)`처럼 붙인다.
