# CashNest 아키텍처 / 기술 스택

> 버전: v0.1 (초안) · 작성일: 2026-11-19 · 관련 문서: [요구사항 정의서](./01-requirements.md)

1차 구현 범위는 [요구사항 §7.1](./01-requirements.md). 1차에서는 소셜 로그인(§4.2), AI 연동(§5), 파일 업로드(§6)를 구현하지 않는다. 이 셋은 2차([요구사항 §7.2](./01-requirements.md))에서 만든다.

## 1. 시스템 구성

```
┌────────────┐  화면 / api  ┌────────────────────┐  HTTP (쿠키 전달)  ┌───────────────────────────┐
│  브라우저    │ ───────────▶ │  Frontend (Next.js) │ ─────────────────▶ │  Backend (Spring Boot)    │
│  (쿠키 보관) │ ◀─────────── │  - Node 서버 렌더링   │ ◀───────────────── │  - REST API               │
└────────────┘              │  - /api rewrites     │                    │  - Spring Security + JWT  │
      │                      └────────────────────┘                    │  - JPA / QueryDSL         │
      │ OAuth2 리다이렉트                                                  │  - Scheduler              │
      ▼                                                                 └──────┬─────────┬──────────┘
┌──────────────────────┐              토큰 교환 / 사용자 정보                       │         │ HTTP(S)
│ Kakao / Naver OAuth  │ ◀──────────────────────────────────────────────────────┘         ▼
└──────────────────────┘                                                 ┌──────────────────────┐
┌──────────────────────┐                                                 │  OpenAI 또는 Ollama  │
│  PostgreSQL          │ ◀──────── JPA ──────── Backend                    │  - 리포트/챗봇 (텍스트) │
└──────────────────────┘                                                 │  - 영수증 (비전)       │
                                                                         └──────────────────────┘
```

- FE와 BE는 분리 배포되는 독립 프로젝트 (모노레포 내 `cashnest-backend/`, `cashnest-frontend/` 디렉터리)
- 브라우저는 FE 주소 하나로 요청한다. `/api`와 OAuth2 경로는 Next.js가 BE로 전달한다.
- 첫 화면 데이터는 Next.js의 Node 서버가 사용자의 쿠키를 BE에 전달해 조회한다.
- 외부 시스템(OpenAI, OAuth 제공자)과 로컬 LLM(Ollama, 선택) 호출은 **BE에서만** 수행. FE는 API 키를 갖지 않음

## 2. 기술 스택

### 2.1 Backend / 2.2 Frontend
- BE: Java 21, Spring Boot, JPA, PostgreSQL → [cashnest-backend/docs/01-stack-and-structure.md](../../cashnest-backend/docs/01-stack-and-structure.md)
- FE: Next.js (React, TypeScript), Node → [cashnest-frontend/docs/01-stack-and-structure.md](../../cashnest-frontend/docs/01-stack-and-structure.md)
- BE/FE 기술 스택과 내부 구조는 각 폴더의 문서가 관리한다. 이 문서는 공통·연동 내용만 다룬다.

### 2.3 인프라 (로컬)
| 구분 | 선택 |
|---|---|
| DB | PostgreSQL 16 (`postgres:16-alpine`, Docker). 호스트 `127.0.0.1:5433` → 컨테이너 5432 |
| 실행 | Docker Compose(`cashnest-backend/docker-compose.yml`)는 postgres만 실행한다. BE·FE는 로컬 프로세스(Gradle, npm)로 실행한다 |

## 3. 디렉터리 구조

```
cashnest/
├─ CLAUDE.md, docs/       # 전체·공통
├─ cashnest-backend/      # CLAUDE.md, docs/, src/, docker-compose.yml(postgres만)
└─ cashnest-frontend/     # CLAUDE.md, docs/, src/
```

- 각 하위 프로젝트 내부 구조는 해당 폴더의 `docs/`를 따른다.

## 4. 인증 흐름

구현 규칙: [BE 쿠키 인증](../../cashnest-backend/docs/security/01-cookie-auth.md) · [FE 쿠키 인증](../../cashnest-frontend/docs/auth/01-cookie-auth.md)

### 4.0 토큰 저장
- Access Token(30분)과 Refresh Token(14일)은 BE가 `HttpOnly` + `Secure` + `SameSite=Lax` 쿠키로만 발급한다.
- 응답 본문, `localStorage`, `sessionStorage`, JavaScript가 읽는 쿠키, JavaScript 메모리에 토큰을 두지 않는다.
- BE는 Access Token을 쿠키에서 읽고 JWT 서명을 검증한다.
- Refresh Token은 보안 난수(`SecureRandom`) 32바이트를 Base64URL(패딩 없음)로 인코딩한 문자열이다. JWT가 아니다.
- DB(`refresh_tokens`)에는 SHA-256 해시(16진수 64자)만 저장한다. 원문은 쿠키에만 있다.
- 로그인할 때마다 행을 하나 만든다(기기·브라우저별 세션). 여러 기기에서 동시에 로그인할 수 있고 세션 수 제한은 없다.
- 만료는 발급 시점부터 14일 고정이다. 재발급으로 연장하지 않는다. 14일이 지나면 다시 로그인한다.
- 교체(rotation)하지 않는다. 재발급은 Access Token만 새로 발급한다.
- CSRF: `SameSite=Lax`와 Spring Security CSRF 토큰(`XSRF-TOKEN` 쿠키 → `X-XSRF-TOKEN` 헤더)을 함께 쓴다. 로그인·재발급 요청도 확인한다.

### 4.1 이메일 로그인
1. `POST /api/auth/login` → 이메일·비밀번호 검증
2. 204 응답의 `Set-Cookie`로 두 토큰 발급
3. 이후 요청은 브라우저가 쿠키를 자동으로 전송

가입 비밀번호 규칙
- 길이: 12자 이상 16자 이하
- 허용 문자: 공백을 제외한 ASCII 출력 문자(`!`부터 `~`까지, 0x21~0x7E)만 쓸 수 있다. 한글·공백·탭 같은 그 밖의 문자는 쓸 수 없다.
- 필수 포함: 영문자(A~Z, a~z) 1개 이상, 숫자(0~9) 1개 이상, 특수문자 1개 이상
- 특수문자: 허용 문자 중 영문·숫자가 아닌 32자 ``!"#$%&'()*+,-./:;<=>?@[\]^_`{|}~``
- BCrypt와의 관계: 최대 16자 ASCII는 16바이트라 BCrypt 입력 한도(72바이트) 안이다.
- BE 가입 DTO(`SignupRequest.password`):
  - `@NotBlank(message = "비밀번호를 입력해주세요.")`
  - `@Size(min = 12, max = 16, message = "비밀번호는 {min}자 이상 {max}자 이하로 입력해주세요.")`
  - `@Pattern(regexp = "^(?=.*[A-Za-z])(?=.*[0-9])(?=.*[^A-Za-z0-9])[!-~]+$", message = "비밀번호는 영문, 숫자, 특수문자를 각각 1개 이상 포함하고 공백·한글 없이 입력해주세요.")`
  - 길이는 `@Size`, 문자 조건은 `@Pattern`이 검사한다. 위반한 제약마다 details가 하나씩 나간다.
- FE 가입 폼의 검증 함수는 아래 순서로 확인하고, 처음 실패한 조건의 문구를 BE message와 같은 문장으로 비밀번호 입력창 아래에 표시한다.
  1. 비어 있음 → "비밀번호를 입력해주세요."
  2. `value.length < 12 || value.length > 16` → "비밀번호는 12자 이상 16자 이하로 입력해주세요."
  3. `!/^(?=.*[A-Za-z])(?=.*[0-9])(?=.*[^A-Za-z0-9])[!-~]+$/.test(value)` → "비밀번호는 영문, 숫자, 특수문자를 각각 1개 이상 포함하고 공백·한글 없이 입력해주세요."
- 비밀번호 확인 칸(FE 전용): 가입 폼에 비밀번호 확인 입력란(`passwordConfirm`)을 비밀번호 입력란 아래에 둔다. BE 요청(`SignupRequest`)에는 보내지 않으므로 BE 검증 대상이 아니다. FE 검증 함수는 제출할 때 아래 순서로 확인하고, 처음 실패한 조건의 문구를 확인 입력란 아래에 표시한다.
  1. 비어 있음(`value === ''`) → "비밀번호 확인을 입력해주세요."
  2. 비밀번호 입력란의 값과 다름 → "비밀번호가 일치하지 않습니다." 앞뒤 공백 제거나 대소문자 변환 없이 그대로 비교한다.
- 확인 칸 검증은 비밀번호 칸 검증 결과와 관계없이 수행한다. 두 칸이 모두 틀리면 각 입력란 아래에 문구가 하나씩 나온다. 예: 둘 다 비어 있으면 "비밀번호를 입력해주세요."와 "비밀번호 확인을 입력해주세요."가 함께 표시된다.
- BE 테스트: 위 경계값(11·12·16·17자, 영문·숫자·특수문자 각각 누락, 공백·한글 포함)으로 DTO 검증 테스트를 만든다. FE 검증 함수도 같은 값으로 테스트한다(FE 테스트 도구가 승인된 경우).
- 로그인 요청(`LoginRequest.password`)에는 가입 규칙을 적용하지 않는다. `@NotBlank(message = "비밀번호를 입력해주세요.")`, `@Size(max = 64, message = "비밀번호는 {max}자 이하로 입력해주세요.")`만 둔다. 64자 이하의 한글 비밀번호는 72바이트를 넘을 수 있으므로, 그런 값으로 로그인하면 500이 아니라 401 `AUTH_INVALID_CREDENTIALS`인지 테스트한다(BCrypt 비교의 동작은 설치한 Spring Security 버전에서 확인한다).
- 테스트 계정(`admin`)은 가입을 거치지 않으므로 이 규칙과 무관하며 로그인할 수 있다.

이메일 규칙
- 정규화: 가입·로그인 요청 모두 이메일의 앞뒤 공백을 지우고 소문자(`Locale.ROOT`)로 바꾼 뒤 처리한다. 요청 DTO의 compact constructor에서 바꾸며 `null`은 그대로 둔다(검증은 제약 어노테이션이 한다).
- 저장: DB에는 정규화한 값을 저장하고 유일 제약(`uk_users_email`)을 이 값에 건다.
- 가입 검증: `@NotBlank(message = "이메일을 입력해주세요.")`, `@Email(message = "이메일 형식이 올바르지 않습니다.")`, `@Size(max = 254, message = "이메일은 {max}자 이하로 입력해주세요.")`
- 로그인 검증: `@NotBlank(message = "이메일을 입력해주세요.")`, `@Size(max = 254, message = "이메일은 {max}자 이하로 입력해주세요.")`. 형식 검사는 하지 않는다.
- 중복 가입: 409 `USER_EMAIL_DUPLICATED`, message "이미 가입된 이메일입니다." 서비스의 사전 확인과 동시 가입으로 인한 DB 유일 제약 위반 모두 같은 409로 응답한다. FE는 `code`로 분기해 이메일 입력창 아래에 표시할 수 있다.
- 로그인 실패는 계정 없음과 비밀번호 불일치를 구분하지 않고 401 `AUTH_INVALID_CREDENTIALS`로 응답한다.
- 알려진 위험: 가입 API로 이메일의 가입 여부를 확인할 수 있다(계정 열거). 1차는 로컬 전용이라 받아들이고, 외부 공개 전에 요청 횟수 제한이나 이메일 인증 기반 가입으로 다시 검토한다.

### 4.2 소셜 로그인 (카카오/네이버)
1. FE → `GET /oauth2/authorization/{kakao|naver}` 페이지 이동 (Next.js가 BE로 전달, Spring OAuth2 Client)
2. 제공자 인증 후 BE 콜백에서 사용자 조회/생성 (`provider` + `providerId`로 식별)
3. BE가 두 토큰 쿠키를 설정한 뒤 FE 캘린더 화면(/calendar)으로 리다이렉트

### 4.3 재발급과 로그아웃
- 화면 요청: Access Token 쿠키가 없으면 Next.js `proxy.ts`가 렌더링 전에 `POST /api/auth/refresh`를 호출해 새 쿠키를 서버 렌더링과 브라우저에 반영
- 브라우저 API 요청: 401이면 `POST /api/auth/refresh` 후 원요청을 한 번 재시도
- 재발급 실패 시 로그인 화면으로 이동
- 재발급 `POST /api/auth/refresh`: `refresh_token` 쿠키 값의 해시로 행을 찾고 `expires_at`이 지나지 않았으면 새 `access_token` 쿠키만 발급한다(204). 쿠키가 없거나, 행이 없거나, 만료됐으면 401 `AUTH_REFRESH_INVALID`(message "로그인이 만료되었습니다. 다시 로그인해주세요.")와 두 쿠키를 지우는 `Set-Cookie`로 응답한다. 화면 요청의 재발급이 실패하면 proxy.ts가 이 `Set-Cookie`를 브라우저에 전달한다.
- 로그인: 요청에 `refresh_token` 쿠키가 있으면 그 행을 먼저 삭제한다(같은 브라우저의 이전 세션 정리). 같은 회원의 만료된 행도 삭제한다. 그다음 새 행을 만든다.
- 로그아웃: 요청 쿠키에 해당하는 행만 삭제한다(현재 기기만 로그아웃). 다른 기기의 세션은 유지된다. 행이나 쿠키가 없어도 204로 응답하고 두 쿠키를 지운다(이미 복사된 Access Token은 만료까지 유효하다. §9-7).
- 모든 기기 로그아웃은 1차 범위 밖이다.

## 5. AI 연동 설계

### 5.1 공통 원칙
- AI 호출은 `ai` 패키지의 서비스 계층에 한정한다. 모델명·온도·타임아웃은 `application.yml`의 `cashnest.ai.openai.*`, `cashnest.ai.ollama.*` 설정값으로 관리한다.
- 구현 전환: 공통 AI 클라이언트 interface 아래 모의 구현(`mock`), API 키 방식(`openai`), 로컬 LLM 방식(`ollama`)을 두고 `cashnest.ai.provider`로 하나만 Bean으로 만든다. 공통 `application.yml`은 `mock`(local·테스트), `application-prod.yml`은 `openai`다. 모의 구현은 입력과 관계없는 기능별 고정 예시를 돌려준다. 한 방식이 실패해도 다른 방식으로 자동 전환하지 않는다(데이터가 사용자가 고르지 않은 곳으로 나가는 일을 막는다). 한도와 세는 기준은 방식과 관계없이 같다.
- `openai`인데 키(`cashnest.ai.openai.api-key` ← `OPENAI_API_KEY`)가 비어 있으면 기동을 멈춘다. 오류 메시지에 키 값을 넣지 않는다. 모르는 사이에 모의 결과를 내거나 인증 없이 호출하는 일을 막는다.
- `ollama`는 키가 필요 없다. 주소(`cashnest.ai.ollama.base-url`)는 이 컴퓨터(`127.0.0.1`, `localhost`, `::1`)만 허용하고 다른 주소면 기동을 멈춘다. 인증도 암호화도 없는 요청으로 가계부 데이터가 밖으로 나가지 않게 하기 위해서다. Ollama의 cloud 모델은 로컬 서버를 거쳐 외부에서 실행되므로 쓰지 않는다.
- 로컬에서 실제 호출을 확인할 때는 저장소의 설정 파일을 바꾸지 않고 실행 인자(`--cashnest.ai.provider=openai` 또는 `ollama`)나 환경변수(`CASHNEST_AI_PROVIDER`)로 바꾸고, OpenAI 키는 환경변수나 `cashnest-backend/.env`(커밋 금지)로 준다.
- 프롬프트에 **식별 정보(이메일·이름) 제외**, 금액·카테고리·날짜 등 필요한 데이터만 전달
- 사용자·기능별 호출 횟수를 DB에 기록하고 한도 초과 시 `429`로 응답한다(한도 수치는 요구사항 §8 #5, 응답은 API 계약의 AI 공통 절).
- 타임아웃은 설정값이다. 자동 재시도는 하지 않는다(한도 차감·중복 호출 방지). 실패하면 `503`으로 응답해 사용자에게 다시 시도하도록 안내한다. 업로드는 요청이 끝난 뒤 처리하므로 AI 실패를 503이 아니라 업로드의 상태와 이유로 알린다(§6). 추출이나 카테고리 추천에 실패하면 업로드가 실패하고, 중복 확인만 실패하면 확인 대기가 되며 `duplicateCheck`로 알린다(API 계약 §8).

### 5.2 월간 리포트
```
요청 → statistics 서비스로 월 집계 생성
     (수입/지출 합계와 잔액, 카테고리별 지출 금액·전월 대비 증감, 상위 지출, 예산·목표 달성률)
     → 집계 JSON + 시스템 프롬프트 → AI 호출(§5.1)
     → 구조화 응답(요약, 잘한 점, 개선점, 제안) → ai_reports 테이블 저장 → 응답
```
- 원본 거래 전체가 아닌 **집계 데이터** 위주로 전달해 토큰 비용과 노출 정보 최소화
- 자동 생성(P1)은 `@Scheduled`로 매월 1일 실행

### 5.3 대화형 챗봇
- **Function Calling(Tool) 방식**: 모델이 필요한 데이터를 BE에 정의된 도구로 조회
  - 예: `getMonthlySummary(yearMonth)`, `getCategorySpending(from, to, category)`, `searchLedgers(...)`
  - 도구 실행 시 **로그인 사용자 ID를 서버에서 주입** → 다른 사용자 데이터 접근 불가 (모델이 userId를 지정하지 않음)
- 대화 이력은 `chat_sessions`, `chat_messages`에 저장, 최근 N개 메시지만 컨텍스트로 전달
- 응답 스트리밍(P1)은 SSE(`text/event-stream`)

### 5.4 영수증 인식
```
사진 접수 → 메모리에서 읽고 방향을 맞추고 줄여 JPEG로 다시 만듦(위치 정보 제거) → 원본 버림
→ 뒤에서 비전 지원 모델에 이미지 + 추출 스키마 전달
→ { 가게 이름, 날짜, 합계 금액, 유형, 품목 요약, 추천 카테고리 }
→ 후보 1건으로 저장(확인 대기) → 사용자 확인·수정 후 거래로 저장
```
- 사진은 파일이나 DB에 저장하지 않는다. AI 응답 원문도 보관하지 않는다.
- AI 결과는 **거래로 자동 저장하지 않는다**(오인식 방지).

## 6. 파일 업로드 흐름
요청·응답과 오류 코드는 [API 계약 §8](./03-api-contract.md), 상태와 테이블은 [데이터 모델 §8](./04-data-model.md), 구현 규칙은 [BE 업로드 처리](../../cashnest-backend/docs/upload/01-upload-processing.md)를 따른다.

```
요청 스레드: 파일 검사·읽기 → 자리 확인 → 사용량 1회 예약 → uploads 행 저장(순서 대기) → 실행기에 넘김 → 응답
작업 스레드: 처리 중으로 바꿈 → 추출 → 카테고리 추천 → 중복 확인 → 후보 저장(확인 대기) 또는 실패
사용자:     상태 확인 → 후보 수정·제외 → 저장(거래 저장과 업로드 삭제를 한 트랜잭션으로)
```

1. `POST /api/uploads`(multipart)는 AI를 기다리지 않고 업로드 번호와 상태를 돌려준다. 파일 읽기와 사진 줄이기는 이 요청 안에서 끝내고 원본은 버린다.
2. 뒤에서 하는 처리는 서버 전체에서 동시에 1건(설정값)이고 10건(설정값)까지 줄을 선다. 새 인프라(메시지 큐 등)는 쓰지 않는다.
3. 화면은 진행 중인 업로드가 있고 보이는 동안만 5초마다 `GET /api/uploads`로 상태를 묻는다. SSE는 쓰지 않는다.
4. `POST /api/uploads/{id}/ledgers`로 확정 저장한다. 보낸 행을 모두 저장하거나 모두 실패한다.
- 입력별 처리: 템플릿 엑셀/CSV는 규칙으로 읽는다. 다른 양식은 BE가 앞쪽 최대 15행에서 아는 열 제목을 찾아 머리글과 열의 뜻을 먼저 정한다. AI에 물을 때는 같은 범위의 행에서 숫자를 모두 9로 바꿔 보내고, BE가 정하지 못한 항목에만 그 답을 쓴다. 전체 행은 BE가 규칙으로 읽는다. 사진과 텍스트는 AI가 거래를 뽑는다.
- 템플릿 컬럼: 날짜, 유형(수입/지출), 금액, 카테고리, 메모, 결제수단.
- 의존 방향: `upload → ai·ledger·category` 한 방향이다.
- 전제: BE는 1대만 띄운다. 기동할 때 남아 있는 진행 중 업로드를 '서버 중단'으로 정리하므로, 같은 DB에 BE를 2대 띄우면 서로의 작업을 실패로 바꾼다.
- 처리 전체의 시간 상한은 두지 않는다. AI 호출마다 시간 제한이 있고 호출은 텍스트가 최대 8번(추출 4번, 중복 확인 4번), 다른 양식이 최대 6번이라 로컬 LLM에서 최대 약 40분이다(순서를 기다린 시간 제외). 취소할 수 있다.

## 7. 공통 규약

| 항목 | 규약 |
|---|---|
| API 경로 | `/api/**`, 리소스 복수형 (`/api/ledgers`) |
| 응답 | 성공은 2xx + `{ data }`(본문이 없으면 204), 실패는 2xx 이외 + `{ code, message, details }`. `success` 필드 없이 HTTP 상태 코드로 판단. SSE·파일 다운로드·OAuth 리다이렉트는 감싸지 않음 ([BE 응답 문서](../../cashnest-backend/docs/api/01-response.md)) |
| 페이징 | `page`, `size` 쿼리 파라미터 |
| 금액 | `long` (원 단위), DB `BIGINT` |
| 날짜 | ISO-8601, Asia/Seoul |
| 설정 분리 | 비밀값은 환경변수. 로컬은 `.env` 파일(커밋 금지), prod는 실행 환경의 환경변수 |

## 8. 로컬 개발 환경
```
docker compose up -d postgres                                # cashnest-backend. 127.0.0.1:5433
./gradlew bootRun --args='--spring.profiles.active=local'    # cashnest-backend. 127.0.0.1:8080
npm run dev                                                  # cashnest-frontend. 127.0.0.1:3000
```
- 로컬 전용: 모든 서버는 127.0.0.1에만 연다. BE는 `application-local.yml`의 `server.address: 127.0.0.1`, FE는 package.json dev 스크립트의 `next dev -H 127.0.0.1`, DB는 compose의 `127.0.0.1:5433`.
- 로컬 로그: `local` 프로파일은 SQL에 넣는 값을 모두 로그에 남긴다. 실제 내역을 올리면 파일 이름과 등록 후보의 내용(날짜, 금액, 메모 등)도 로컬 로그에 남는다. 로그를 파일로 저장하거나 다른 사람에게 보낼 때 주의한다.
- 브라우저 주소는 `http://localhost:3000`이다. 확인 브라우저는 Chrome 또는 Edge다. `Secure` 쿠키의 http://localhost 동작은 [FE 쿠키 인증의 확인 목록](../../cashnest-frontend/docs/auth/01-cookie-auth.md)에서 확인한다.
- FE가 BE를 부르는 주소는 `BE_INTERNAL_URL=http://127.0.0.1:8080`이다. localhost를 쓰지 않는다: Node가 localhost를 IPv6(::1)로 먼저 해석하면 127.0.0.1에만 연 BE에 연결하지 못할 수 있다.
- 환경변수 위치: compose와 BE는 `cashnest-backend/.env`를 함께 읽는다. 둘 다 `cashnest-backend` 폴더에서 실행한다(IDE 실행 구성도 작업 폴더를 `cashnest-backend`로 둔다). BE는 `application-local.yml`의 `spring.config.import: optional:file:.env[.properties]`로 읽으며, 이 경로는 실행 폴더 기준이다. be-db-config에서 `cashnest-backend` 폴더의 local bootRun이 이 파일로 DB에 연결되는 것을 확인했다. FE는 `cashnest-frontend/.env.local`을 읽는다. 모두 커밋하지 않고 예시는 각 폴더의 `.env.example`(`cashnest-backend/.env.example`, `cashnest-frontend/.env.example`)에 둔다.
- 프로파일: `local`(로컬 개발)과 `prod`(배포용) 두 개이며 dev는 두지 않는다. 실행할 때 반드시 지정한다. 지정하지 않으면 DB 설정이 없어 기동하지 않는다. `prod`는 설정 파일만 있으며 배포(서버, 스크립트, 접속 제한)는 1차 범위 밖이다. 파일별 역할은 [BE 스택 §3](../../cashnest-backend/docs/01-stack-and-structure.md)을 따른다.
- 1차에 필요한 환경변수: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`(BE), `BE_INTERNAL_URL`(FE). `OPENAI_API_KEY`, `KAKAO_CLIENT_ID`, `KAKAO_CLIENT_SECRET`, `NAVER_CLIENT_ID`, `NAVER_CLIENT_SECRET`은 해당 기능 착수 때 추가한다. 1차 BE는 이 값 없이 기동해야 한다.
- 2차(ai-base)부터 `OPENAI_API_KEY`는 `cashnest.ai.provider=openai`일 때만 필요하다. local·테스트는 `mock`이라 이 값 없이 기동한다. `KAKAO_*`·`NAVER_*`는 social-auth 착수 때 추가한다.
- 로컬 LLM(선택)을 쓰려면 Ollama를 켜고(기본 `127.0.0.1:11434`) `ollama pull qwen3.5:4b`로 모델을 받는다. 이 프로젝트에서 사용 조건을 충족한 것으로 확인한 조합은 Ollama 0.40.26과 `qwen3.5:4b`다. 모델, Ollama 버전, 컴퓨터 중 하나라도 바뀌면 [BE AI 호출 규칙 13](../../cashnest-backend/docs/ai/01-ai-call.md)에 따라 먼저 확인한다. `--cashnest.ai.provider=ollama`로 BE를 실행한다. 환경변수는 필요 없다. BE는 기동할 때 Ollama 연결을 검사하지 않으며, 꺼져 있거나 모델이 없으면 AI 요청이 503이고 사용량은 늘지 않는다(업로드는 §5.1을 따른다). CPU만 쓰는 PC에서는 한 번에 1분 안팎이 걸린다(2026-12-28 실측, 입력이 길면 더 걸린다).

### 테스트 계정 (local 전용)
- 계정: `admin@cashnest.local` / `admin`. 이후 작업의 실행 확인은 이 계정으로 한다.
- 생성: `@Profile("local")` Bean(`global/config/LocalTestAccountInitializer`, `ApplicationRunner` 구현)이 기동할 때 이 이메일의 회원이 없을 때만 만든다. 비밀번호는 `PasswordEncoder`(BCrypt)로 해시해 저장한다. 이미 있으면 아무것도 바꾸지 않는다(비밀번호를 되돌리지 않는다).
- 생성 경로: 가입 API와 같은 회원 등록 서비스 메서드를 호출한다(요청 DTO 검증을 거치지 않는 내부 메서드). 회원 등록에 딸린 처리(예: 기본 카테고리 복사, [데이터 모델 §4](./04-data-model.md))도 테스트 계정에 같이 적용된다. category topic 전에 이미 만들어진 테스트 계정은 V3가 복사한다.
- 공통 Flyway 마이그레이션에 넣지 않는다. `local`이 아닌 프로파일(테스트, `prod`)에서는 생기지 않는다.
- 가입 비밀번호 규칙은 로그인 요청에 적용하지 않으므로 `admin`(5자)으로 로그인할 수 있다.
- 비밀번호를 로그에 남기지 않는다.
- 필수 테스트: (1) `local`이 아닌 프로파일에서 이 Bean이 등록되지 않고 계정이 생기지 않는다. (2) `local`에서 기동하면 계정이 한 번 생기고, 이미 있으면 중복 생성이나 비밀번호 변경이 없다. (3) 이 계정으로 `POST /api/auth/login`을 보내면 204다.

## 9. 가정 / 미결 사항
| # | 내용 | 상태 |
|---|---|---|
| 1 | FE는 Next.js(App Router) + TypeScript를 사용 — FE 문서 참고 | 결정 |
| 2 | OpenAI 연동에 Spring AI 2.1.0을 쓴다. starter 없이 `OpenAiChatModel`을 직접 구성한다(BE 스택 문서). 실제 OpenAI 호출은 키가 없어 확인하지 않았다(⚠ 검증 전). Tool calling은 ai-chat topic에서 같은 ChatModel로 확인한다(2026-12-27, ai-base). 로컬 LLM(Ollama)도 같은 모듈로 Ollama의 OpenAI 호환 주소(`/v1`)를 부른다(2026-12-28) | 결정 |
| 3 | OpenAI 모델은 텍스트(`cashnest.ai.openai.text-model`)와 비전(`cashnest.ai.openai.vision-model`) 설정값으로 바꿀 수 있다. 기본값은 둘 다 `gpt-4o-mini`다(이미지 입력과 JSON schema 구조화 출력 지원 기준. 2026-12-27 제공 여부 미확인). 키가 생기면 비용·품질을 비교해 정한다 | 가정 |
| 4 | 업로드 원본(영수증 사진, 엑셀/CSV, 텍스트)은 저장하지 않는다. 접수 중에도 임시 파일을 만들지 않고 메모리에서만 다룬다. 파일 저장소를 두지 않는다(2026-12-29) | 결정 |
| 5 | 모노레포(`cashnest-backend/`, `cashnest-frontend/`) 구성 | 가정 |
| 6 | 클라우드 배포 구성은 범위 외 (추후 별도 문서) | 범위 외 |
| 7 | 로그아웃 후 남은 Access Token: JWT 필터는 서명·만료만 검증하며 DB를 조회하지 않는다. 복사해 둔 Access Token은 만료(최대 30분)까지 통과한다. 1차(로컬 전용)에서 받아들이는 위험이다. 회원 탈퇴(AUTH-08) 착수 때 삭제된 회원의 토큰 처리와 함께 다시 검토한다 | 결정 |
| 8 | 여러 기기: 로그인마다 refresh_tokens 행 1개, 로그아웃은 현재 기기만, 교체 없음, 14일 고정 만료 (§4.0·§4.3) | 결정 |
| 9 | 1차는 로컬 전용(127.0.0.1)이다. 외부 접속·배포 환경의 쿠키 도메인·CORS·HTTPS 설정은 범위 밖 | 결정 |
| 10 | Refresh Token 저장은 1차에 DB(`refresh_tokens`)를 쓴다(§4.0). Redis 등 별도 저장 구성은 추후 검토한다 | 결정 |
| 11 | 로컬 LLM 기본 모델은 텍스트와 비전 모두 `qwen3.5:4b`이고 설정값(`cashnest.ai.ollama.text-model`, `vision-model`)으로 각각 바꾼다. 시간 제한은 5분이다(OpenAI는 30초). 2026-12-28 가짜 데이터로 한 번씩 확인한 결과이며 정확도 비교는 하지 않았다 | 결정 |
| 12 | 로컬 LLM의 긴 입력: BE는 컨텍스트 크기를 지정하지 않는다. Ollama 서버에서 확인한 크기는 4,096 token과 32,768 token이다. 컨텍스트를 넘는 입력을 Ollama 0.40.26의 기본 모델 `qwen3.5:4b`는 HTTP 400으로 거절했다. 이 경우 BE는 503으로 응답하고 사용량을 돌려준다(업로드는 §5.1을 따른다). `qwen3:8b`는 `/v1`에서 오류 없이 잘라(5017 token 중 2050 token만 처리) 200을 주어 일부 거래가 빠진 결과가 정상으로 보이므로 기본값으로 쓰지 않는다(2026-12-28, Ollama 0.40.26). macOS의 Ollama 0.31.1에서는 `qwen3.5:4b`도 컨텍스트를 넘는 입력에 HTTP 200으로 답했고 입력 앞부분이 잘린 것으로 추정한다. `json_schema`로 요청한 형식도 지키지 않았다. 같은 컴퓨터에서 0.40.26으로 올린 뒤에는 컨텍스트를 넘는 입력을 HTTP 400으로 거절했고, 컨텍스트 안의 입력에는 요청한 형식대로 답했다(2026-12-31, [PL 보고](../reports/pl/2026-12-29-upload.md) 5.11절). 모델, Ollama 버전, 컴퓨터 중 하나라도 바뀌면 사용 전에 BE AI 호출 규칙 13의 두 조건을 다시 확인한다. 긴 입력은 나눠 보낸다: 텍스트는 10줄씩 최대 4번, 중복 확인은 10쌍씩 최대 4번(2026-12-30), 다른 양식은 앞쪽 15행만 보낸다(2026-12-29). 실제 Ollama에서 텍스트 20줄이 275~281초로 5분 제한에 너무 가까워 10줄로 줄였다. 2026-12-29에는 중복 20쌍을 확인하는 데 약 147초가 걸렸지만, 다음 날에는 13쌍을 확인하는 데 178~184초가 걸렸다. 20쌍이면 5분 제한에 가까울 것으로 보고 한 번에 보내는 쌍을 10쌍으로 줄였다. 40쌍을 10쌍씩 4번 보냈을 때 호출마다 126~183초가 걸렸고, 접수부터 완료까지는 618초가 걸렸다. 판정은 40/40이 맞았다(2026-12-30, 1회 측정). 측정 중 다른 작업이 겹쳤고 그 영향은 따로 재지 않았다. 다른 양식은 중복 확인 없이 은행 내역 14행을 처리하는 데 96초, 카드 내역 60행을 처리하는 데 74초가 걸렸다(2026-12-29). 모두 가상 데이터로 쟀다([PL 보고](../reports/pl/2026-12-29-upload.md) 5.3~5.6절). 10줄 한 번은 144~169초(줄마다 399자면 223초), 40줄(4번)은 647초였고 40/40이 맞았다(2026-12-29, 가상 데이터) | 결정 |
