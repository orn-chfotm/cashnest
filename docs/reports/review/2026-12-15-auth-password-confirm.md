# auth 회원가입 비밀번호 확인 칸 리뷰 (2026-12-15)

- task: auth / design: auth-r2 / 주제 라벨: auth-password-confirm
- 대상: `develop-auth-PA6` HEAD 024bfdb, 기준 `develop-auth` 3588bfb
  - a15c518 test: 확인 칸 검증·화면·요청 테스트와 최소 골격(red)
  - 024bfdb feat: 비밀번호 확인 검증과 요청 변환 구현
- 결론: 필수 0, 권장 1.

## 1. 변경 범위

`git diff --stat develop-auth develop-auth-PA6`: 7파일(+190/-20), 모두 `cashnest-frontend/src/features/user/`.
- schema: `signupForm.schema.ts`(+test)
- hook: `useSignupForm.ts`(+test)
- view: `SignupForm.view.tsx`(+test), `PasswordField.view.tsx`

`git diff --stat a15c518 024bfdb`: `useSignupForm.ts`, `signupForm.schema.ts` 2파일뿐. red 이후 테스트 diff 없음. BE·API 계약·범위 밖 파일 변경 없음.

## 2. 보안

- 요청 본문: `useSignupForm.ts`의 `run` 안에서 `toSignupRequest(values)` 결과만 `signup`·`login`에 넘긴다. `toSignupRequest`(`signupForm.schema.ts:20-22`)는 `{ email, password }`만 새 객체로 만든다. 이전 코드는 `signup(values)`로 상태 객체를 그대로 보냈으므로, 변환이 없었다면 `passwordConfirm`이 본문에 실렸을 것이다. 변환 추가로 막혔다. 반환 타입 `SignupRequest`(`user.types.ts`)도 `{email, password}`로 그대로다.
- 테스트 `sends only email and password to signup and login`이 `toHaveBeenCalledWith({ email, password })`로 정확한 인자를 단언한다. `toHaveBeenCalledWith`는 추가 키가 있으면 실패하므로 `passwordConfirm` 누출을 잡는다.
- 로그·URL·저장소: 변경 파일에 `console`, `localStorage`/`sessionStorage`, 쿼리 문자열 사용 없음. 기존 `handleRequestError.ts:14`의 `console.error(error)`는 변경 전과 같고 요청 본문 구성도 이전과 같아 노출 범위가 늘지 않았다.
- `handleFormError` FIELDS는 `['email', 'password']` 그대로. 확정 사항과 같다.
- 확인 칸 `autoComplete="new-password"`, `type="password"`(보기 토글 전) 유지.

## 3. view-logic 분리

- 검증: `validateSignupPasswordConfirm`과 `validateSignupForm` 통합이 schema 파일에 있다. 상태 없는 일반 함수(`form/01-validation.md` 규칙 1·2).
- 변환: `toSignupRequest`가 schema 파일에 있다. 문서 예시 `toTransactionRequest`와 같은 위치·형태.
- 훅: `INITIAL`에 `passwordConfirm: ''` 추가, 제출 시 변환만 추가. `onChange`는 수정한 칸 오류만 지우는 기존 동작 그대로.
- view: `SignupForm.view.tsx`는 `PasswordFieldView`에 값·오류·핸들러를 넘기기만 한다. 검증·요청 코드 없음.

## 4. 확정 사항 대조

| 항목 | 확정값 | 구현 | 판정 |
|---|---|---|---|
| 빈 값 문구 | 비밀번호 확인을 입력해주세요. | `signupForm.schema.ts:11` | 같음 |
| 불일치 문구 | 비밀번호가 일치하지 않습니다. | `signupForm.schema.ts:14` | 같음 |
| 비교 | trim 없음, 완전 일치 | `passwordConfirm === ''`, `passwordConfirm !== password` | 같음(공백·대소문자 차이 테스트 있음) |
| 독립 검증 | 비밀번호 칸 결과와 무관 | `validateSignupForm`에서 password 결과와 별개로 항상 실행 | 같음(`password: 'abc'` 사례에서 두 오류 동시 표시 테스트) |
| 입력 중 처리 | 수정한 칸 오류만 지움, 재검증은 제출 시 | `onChange`가 `[name]`만 undefined | 같음(비밀번호 수정 시 확인 오류 유지, 확인 수정 시 이메일 오류 유지 테스트) |
| 위치 | 비밀번호 아래, 규칙 박스 위 | `SignupForm.view.tsx` 순서 | 같음 |
| 요청 인자 | `{email, password}` | `toSignupRequest` | 같음 |

## 5. LoginForm 영향·접근성

- `PasswordFieldView`의 `name`·`label` 기본값이 `'password'`·`'비밀번호'`라 `LoginForm.view.tsx`(인자 없이 사용)의 id·name·label 출력은 변경 전과 같다. LoginForm 파일 변경 없음.
- `Label htmlFor={name}`과 `Input id={name}`이 같은 값으로 연결된다. 회원가입 폼의 두 input id는 `password`, `passwordConfirm`으로 중복 없음.
- `getByLabelText('비밀번호')`는 기본 완전 일치라 '비밀번호 확인'과 섞이지 않는다.
- 권장 R1 참조: 보기 토글 버튼 두 개의 접근 가능한 이름이 같다.

## 6. 테스트

- schema: V3 5건(빈 값, 불일치, 공백 차이, 대소문자 차이, 일치) + 통합 3건. 기대 문구가 리터럴.
- hook: 빈 확인 시 요청 없음, 불일치 시 signup·login 모두 미호출, 정확한 요청 인자, 비밀번호 수정 시 확인 오류 유지, 확인 수정 시 확인 오류만 제거. 확정 사항과 1:1 대응.
- view: 확인 칸이 비밀번호 메시지 아래·확인 메시지 위 배치, 불일치 표시 후 확인 칸 수정 시 제거.
- a15c518 이후 테스트 diff 없음(1절).

## 7. 실행 증거

재실행하지 않았다. 지시서의 PA 증거를 재사용한다: 024bfdb에서 `npm --prefix cashnest-frontend test` 종료 0(13 files 66 tests), build 종료 0, a15c518에서 test 종료 1(새 동작 13개 실패). 대상 커밋이 같고 리뷰는 git 객체만 읽어 재현 필요 없음. PL이 병합 후 통합 검증을 실행한다.

## 8. 지적

- 필수: 없음
- 권장
  - R1 `cashnest-frontend/src/features/user/components/PasswordField.view.tsx:44` — 회원가입 폼에 '보기' 버튼이 두 개가 되면서 둘 다 접근 가능한 이름이 '보기'/'숨기기'로 같다. 스크린리더 사용자는 어느 칸의 토글인지 구분하기 어렵다. 수정: 버튼에 `aria-label={`${label} ${visible ? '숨기기' : '보기'}`}` 또는 `aria-controls={name}`을 추가한다. 로그인 폼 표시 문구는 그대로 유지된다. 기존 테스트가 버튼 이름으로 조회하는지 확인 후 반영한다.

참고(지적 아님): `form/01-validation.md` 규칙 1의 "입력창 name은 BE 요청 필드 이름과 같게"에 FE 전용 칸(`passwordConfirm`) 예외가 없다. PL이 기록한 CTO 문서 보강 후보(새 문구)와 함께 다루면 된다.
