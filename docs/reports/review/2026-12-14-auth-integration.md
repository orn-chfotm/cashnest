# auth 통합 리뷰 (develop-auth 6944c8e, develop 대비)

- 대상: FE 인증 기반(PA2), FE 화면(PA3), BE·FE 계약 정합성. PA1·PA4 BE는 기존 리뷰(`2026-12-14-auth-pa1.md`, `2026-12-14-auth-pa4.md`)를 따르고 이번에는 FE와 맞물리는 부분만 다시 봤다.
- 실행: 빌드·테스트는 실행하지 않았다(지시). PL 결과(BE 144/144 at 580af87, FE 49/49·build 0 at 6944c8e)를 근거로 쓴다. `.env` 계열 파일은 열지 않았다.
- 결론: **필수 1건, 권장 6건.** 보안·정합성에서 막는 결함은 없다. 필수 1건은 view/hook 분리 규약 위반이다.

## 1. 보안

| 항목 | 결과 | 근거 |
|---|---|---|
| 토큰의 JS 접근 | 문제 없음 | FE 코드는 `access_token`·`refresh_token`을 읽거나 저장하지 않는다. `document.cookie`는 `csrf.api.ts`에서 `XSRF-TOKEN` 존재 확인에만 쓴다. BE `AuthCookieFactory`는 두 토큰을 `HttpOnly; Secure; SameSite=Lax; Path=/`로 발급한다. `login()`은 응답 본문을 쓰지 않는다 |
| 401 재발급 1회·무한 루프 | 문제 없음 | `client.ts`: `refreshing ??=`로 동시 401이 한 재발급을 공유, `finally`에서 해제. 재시도 전에 `_retried = true`, 재시도 요청의 401은 `!config._retried`로 다시 재발급하지 않는다. 재발급은 인터셉터 없는 `refreshClient`로 보내 재귀가 없다. `/api/auth/` 요청은 제외(로그인 401 포함). 쿠키 인증 문서 규칙 4 예제와 같다 |
| CSRF 헤더 | 문제 없음 | `api`·`refreshClient` 모두 `xsrfCookieName: 'XSRF-TOKEN'`, `xsrfHeaderName: 'X-XSRF-TOKEN'`. BE `CsrfCookieRepository` 쿠키 이름 `XSRF-TOKEN`, `httpOnly(false)`, `Path=/`, Spring `spa()` 기본 헤더 `X-XSRF-TOKEN`과 일치. 가입·로그인 전 `ensureCsrfCookie()`로 `GET /api/auth/csrf` 선발급(계약 §auth). 로그인 응답의 CSRF 재발급(PA4 W1)은 `Path=/`라 기존 쿠키를 덮어쓴다 |
| proxy.ts | 문제 없음(권장 1) | 규칙 3 예제와 같다. 성공 시 요청 쿠키 교체 + `Set-Cookie` 전달, 실패 시 BE 삭제 `Set-Cookie` 전달. matcher가 `/api`를 제외해 rewrites 요청과 겹치지 않는다. 보호 경로는 proxy가 아니라 서버 조회(`serverGet` 401 → `redirect('/login')`)가 막는다. 문서 설계와 같다. BE 연결 실패 시 `fetch` 예외 처리 없음(권장 R4) |
| 오픈 리다이렉트 | 없음 | 이동 대상은 리터럴 `'/'`(`router.push`)와 `'/login'`(`window.location.assign`)뿐이다. `next`/`returnUrl` 같은 쿼리 값을 쓰지 않는다 |
| 서버 쿠키 전달(fetchMe) | 문제 없음 | `user.server.api.ts`가 `server-only`, `serverGet`이 `headers().get('cookie')`를 `BE_INTERNAL_URL`(서버 전용 env)로만 보낸다. proxy가 교체한 요청 헤더를 같은 렌더링이 읽는 구조. 토큰을 props·로그로 넘기지 않는다 |
| 참고 | - | proxy는 Lax 쿠키가 실리는 교차 사이트 최상위 GET에서도 재발급 POST를 대신 보낸다. 결과가 access 쿠키 재발급뿐이라 상태 변경 위험은 없다고 판단한다 |

## 2. 계약 정합성 (테스트 mock 코드 포함)

| 경로 | 구현이 의존하는 것 | 실제 BE 응답 | 판정 |
|---|---|---|---|
| 400 폼 오류 | `isFieldError`: status 400 + `details.length > 0`. `details[].field`를 폼 필드 이름과 맞춰 `reason` 표시. 맞지 않는 field는 alert | `GlobalExceptionHandler`: `INVALID_INPUT` + `Detail(error.getField(), reason)`. `SignupRequest`/`LoginRequest` 필드 이름 `email`·`password` | 정상. `code`에 의존하지 않는다 |
| 400 details 없음(`BAD_REQUEST`) | `handleRequestError` → `message` alert | `BAD_REQUEST`, details 없음 | 정상 |
| 409 중복 이메일 | status 409 **그리고** `code === 'USER_EMAIL_DUPLICATED'` → 이메일 입력창 아래 BE `message` | `UserExceptionCode.EMAIL_DUPLICATED("USER_EMAIL_DUPLICATED", 409)` | 정상. 계약·아키텍처 §4.1·PM Q6-a와 같다 |
| 로그인 401 | `handleFormError` → `isFieldError` 아님 → `handleRequestError`: `/api/auth/` 요청이라 `/login` 이동 없이 `message` alert | `AUTH_INVALID_CREDENTIALS`, "이메일 또는 비밀번호가 올바르지 않습니다." | 정상. PM Q6 alert 결정과 B1 시안과 같다 |
| 5xx | `messageOf`: `message` → 없으면 기본 문구 alert | `INTERNAL_ERROR` | 정상 |
| `/api/users/me` 401(브라우저) | 재발급 대상(`/api/auth/` 아님). 실패 시 `/login` 이동 | 계약 "`/api/users/me`는 재시도 대상" | 정상 |

- 테스트 mock의 `COMMON_VALIDATION_FAILED`, `COMMON_INTERNAL_ERROR`, `EXPIRED`는 계약에 없는 코드다. 구현은 400·500에서 `code`를 보지 않으므로 실제 BE 응답(`INVALID_INPUT`, `INTERNAL_ERROR`, `UNAUTHORIZED`)에서도 같은 분기를 탄다. 동작 결함은 아니지만 테스트가 계약을 문서화하지 못하므로 권장 R3로 둔다.
- 가입 이메일 형식 검사를 FE에서 하지 않는 것은 PM Q6-a 결정과 같다. 비밀번호 검증 순서·문구는 아키텍처 §4.1과 같다(정규식은 `[\x21-\x7E]+` + 영문·숫자·비영숫자 3개 검사로 나눴고 의미가 같다).

## 3. 아키텍처 규약

- 폴더·이름: `app/(auth)/{login,signup}/page.tsx` 조립만, 도메인 코드는 `features/user/{api,components,hooks,schemas,types}`, 공통은 `shared/{api,hooks,lib,ui}`. 접미사(`.view.tsx`, `.api.ts`, `.server.api.ts`, `.schema.ts`, `.types.ts`) 준수. 의존 방향 `app → features → shared` 위반 없음(`shared`가 `features`를 import하지 않음).
- 폼: 검증은 schema, 제출은 훅(`useLoginForm`, `useSignupForm`), view는 훅 결과만 사용. 비밀번호 보기 토글은 view의 간단한 상태로 규약 표와 맞다.
- 위반: `LogoutButton.view.tsx`가 view에서 브라우저 API 함수를 직접 호출한다(필수 F1).

## 4. 디자인(auth-r2 B1)

- 로그인·가입: 분할 화면, 브랜드 패널 그라데이션 `#1e40af → #0f1f4d`, 주색 `#1e3a8a`, 탭, 비밀번호 보기, 규칙 박스, 모바일 상단 띠 축소가 시안과 맞다. 색은 `globals.css`의 shadcn 변수로 적용했다(selection note와 같음).
- 차이: 임시 홈 본문("환영합니다", "로그인한 계정: …", 대시보드 자리 점선 박스)이 없고 헤더만 있다(권장 R6). PM Q2-a 요구("로그인한 이메일과 로그아웃 버튼")는 충족한다. 가입 데스크톱 브랜드 패널에 시안에 없는 막대 그래프가 함께 나온다(같은 R6).

## 5. 지적

### 필수

**F1. view에서 API 호출 — `cashnest-frontend/src/features/user/components/LogoutButton.view.tsx:5,11`**
- 문제: `import { logout } from '../api/auth.api'` 후 `onClick={() => run(logout)}`. `cashnest-frontend/docs/component/02-view-logic.md` 표는 "브라우저의 API 호출 → 항상 훅으로 분리"이고, 규칙 1 예제(`DeleteTransactionButtonView` + `useDeleteTransaction`)가 정확히 이 경우다.
- 수정: `features/user/hooks/useLogout.ts`에 `useRequest`와 `logout` 호출을 옮겨 `{ onLogout, isPending }`을 반환하고 view는 그것만 쓴다. 기존 `LogoutButton.view.test.tsx`는 `auth.api`의 `logout`을 mock하므로 그대로 통과해야 한다(테스트 수정 불필요 여부를 PA가 확인).

### 권장

**R1. 홈의 서버 조회 4xx 처리 — `cashnest-frontend/src/app/page.tsx:6-8`**
- 401 이외의 실패를 `throw`해 `error.tsx`로 보낸다. 오류 처리 문서 표는 "서버 조회 그 밖의 4xx → `message`를 화면에 렌더링, 5xx만 `error.tsx`"이다(5xx는 이미 `serverGet`이 throw). 또 `app/error.tsx`가 없어 Next 기본 오류 화면이 나온다.
- 수정: `if (!result.ok) return <p>{result.error.message}</p>;`(디렉터리 문서 규칙 3 예제 형태). `error.tsx`는 다음 topic의 `(main)` 레이아웃 때 추가해도 된다.

**R2. page.tsx에 화면 마크업 — `cashnest-frontend/src/app/page.tsx:12`**
- 헤더 마크업이 page에 있다. 디렉터리 규칙 5 "page.tsx는 조립만". 임시 홈이라 영향은 작다.
- 수정: `features/user/components/HomeHeader.view.tsx`(이름 예시)로 옮기고 page는 `fetchMe` 결과를 props로 넘긴다. R6과 함께 처리하면 된다.

**R3. 테스트 mock 오류 코드가 계약과 다름**
- `cashnest-frontend/src/features/user/hooks/useLoginForm.test.ts:86`, `useSignupForm.test.ts:74` `COMMON_VALIDATION_FAILED` → `INVALID_INPUT`
- `useSignupForm.test.ts:104` `COMMON_INTERNAL_ERROR` → `INTERNAL_ERROR`
- `cashnest-frontend/src/shared/api/client.test.ts:85,89` `EXPIRED` → `UNAUTHORIZED`
- 단언에는 영향이 없다. 다음 테스트 보완 기회에 계약 리터럴로 맞추면 된다(TDD 규칙상 테스트 변경은 PL 판단).

**R4. proxy의 BE 연결 실패 — `cashnest-frontend/src/proxy.ts:10`**
- `fetch` 예외(BE 중지, `BE_INTERNAL_URL` 누락)를 잡지 않아 access 쿠키가 없고 refresh 쿠키가 있는 사용자는 `/login`을 포함한 모든 화면이 500이 된다.
- 수정안: `try/catch`로 감싸 실패 시 `NextResponse.next()`(이후 서버 조회가 401/5xx로 처리). 코드가 보호 문서(`docs/auth/01-cookie-auth.md` 규칙 3) 예제와 같으므로 **문서 예제도 함께 바꾸는 CTO 후보**로 올린다.

**R5. `refreshClient` export — `cashnest-frontend/src/shared/api/client.ts:16`**
- 문서 예제는 모듈 내부 상수다. 테스트에서 adapter를 바꾸려고 export한 것으로 보인다. 다른 코드가 인터셉터 없는 인스턴스로 요청을 보낼 여지가 생기므로, 주석으로 "테스트 전용, 앱 코드에서 import 금지"를 남기거나 테스트를 `axios` adapter mock으로 바꾸는 것을 권장한다.

**R6. 임시 홈·가입 패널의 시안 차이 — `cashnest-frontend/src/app/page.tsx:10-19`, `cashnest-frontend/src/features/user/components/AuthShell.view.tsx:19`**
- B1 임시 홈의 본문("환영합니다", "로그인한 계정: {email}", 대시보드 자리 점선 박스)이 없다. 가입 화면 데스크톱 패널은 시안에 막대 그래프가 없는데 구현은 로그인과 같이 그린다.
- 수정: 홈 본문 추가(R2의 view에), 막대는 `active === 'login'`일 때만. 사용자 브라우저 디자인 검수에서 함께 판단해도 된다.

## 6. CTO 후보
- R4: `cashnest-frontend/docs/auth/01-cookie-auth.md` 규칙 3 예제에 BE 연결 실패 처리 추가 여부.

## 7. 남은 확인(리뷰 범위 밖, PL 로컬·사용자 검수)
- PL 로컬 실행 5번 refresh 403 미판정, FE :3000 경유 흐름 미실시. 쿠키 인증 문서 "첫 구현 때 확인할 것"(proxy 교체 쿠키의 같은 요청 반영, rewrites의 `Set-Cookie`·`X-XSRF-TOKEN` 전달, `http://127.0.0.1`·`localhost`의 `Secure` 쿠키, 재발급 실패 시 삭제 쿠키 유지, 여러 탭)은 브라우저 확인 전까지 완료로 보지 않는다.
- 가입 성공 후 로그인만 실패하면 계정은 생성된 상태로 alert만 뜬다. 계약(자동 로그인 없음, FE가 이어서 로그인)대로의 동작이며 재시도 시 409가 된다. 결함으로 보지 않았다.
