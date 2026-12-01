# CashNest 아키텍처 / 기술 스택

> 버전: v0.1 (초안) · 작성일: 2026-11-19 · 관련 문서: [요구사항 정의서](./01-requirements.md)

## 1. 시스템 구성

```
┌────────────┐  화면 / api  ┌────────────────────┐  HTTP (쿠키 전달)  ┌───────────────────────────┐
│  브라우저    │ ───────────▶ │  Frontend (Next.js) │ ─────────────────▶ │  Backend (Spring Boot)    │
│  (쿠키 보관) │ ◀─────────── │  - Node 서버 렌더링   │ ◀───────────────── │  - REST API               │
└────────────┘              │  - /api rewrites     │                    │  - Spring Security + JWT  │
      │                      └────────────────────┘                    │  - JPA / QueryDSL         │
      │ OAuth2 리다이렉트                                                  │  - Scheduler              │
      ▼                                                                 └──────┬─────────┬──────────┘
┌──────────────────────┐              토큰 교환 / 사용자 정보                       │         │ HTTPS
│ Kakao / Naver OAuth  │ ◀──────────────────────────────────────────────────────┘         ▼
└──────────────────────┘                                                 ┌──────────────────────┐
┌──────────────────────┐                                                 │  OpenAI API          │
│  PostgreSQL          │ ◀──────── JPA ──────── Backend                    │  - 리포트/챗봇 (텍스트) │
└──────────────────────┘                                                 │  - 영수증 (비전)       │
┌──────────────────────┐                                                 └──────────────────────┘
│  파일 저장소 (로컬 볼륨) │ ◀── 영수증 이미지 / 업로드 파일
└──────────────────────┘
```

- FE와 BE는 분리 배포되는 독립 프로젝트 (모노레포 내 `cashnest-backend/`, `cashnest-frontend/` 디렉터리)
- 브라우저는 FE 주소 하나로 요청한다. `/api`와 OAuth2 경로는 Next.js가 BE로 전달한다.
- 첫 화면 데이터는 Next.js의 Node 서버가 사용자의 쿠키를 BE에 전달해 조회한다.
- 외부 시스템(OpenAI, OAuth 제공자) 호출은 **BE에서만** 수행. FE는 API 키를 갖지 않음

## 2. 기술 스택

### 2.1 Backend / 2.2 Frontend
- BE: Java 21, Spring Boot, JPA, PostgreSQL → [cashnest-backend/docs/01-stack-and-structure.md](../../cashnest-backend/docs/01-stack-and-structure.md)
- FE: Next.js (React, TypeScript), Node → [cashnest-frontend/docs/01-stack-and-structure.md](../../cashnest-frontend/docs/01-stack-and-structure.md)
- BE/FE 기술 스택과 내부 구조는 각 폴더의 문서가 관리한다. 이 문서는 공통·연동 내용만 다룬다.

### 2.3 인프라 (로컬)
| 구분 | 선택 |
|---|---|
| DB | PostgreSQL 16 (Docker) |
| 실행 | Docker Compose (postgres, backend, frontend) |

## 3. 디렉터리 구조

```
cashnest/
├─ CLAUDE.md, docs/       # 전체·공통
├─ cashnest-backend/      # CLAUDE.md, docs/, src/
├─ cashnest-frontend/     # CLAUDE.md, docs/, src/
└─ docker-compose.yml
```

- 각 하위 프로젝트 내부 구조는 해당 폴더의 `docs/`를 따른다.

## 4. 인증 흐름

구현 규칙: [BE 쿠키 인증](../../cashnest-backend/docs/security/01-cookie-auth.md) · [FE 쿠키 인증](../../cashnest-frontend/docs/auth/01-cookie-auth.md)

### 4.0 토큰 저장
- Access Token(30분)과 Refresh Token(14일)은 BE가 `HttpOnly` + `Secure` + `SameSite=Lax` 쿠키로만 발급한다.
- 응답 본문, `localStorage`, `sessionStorage`, JavaScript가 읽는 쿠키, JavaScript 메모리에 토큰을 두지 않는다.
- BE는 Access Token을 쿠키에서 읽고 JWT 서명을 검증한다.
- Refresh Token은 DB에 저장(해시)하여 로그아웃·탈퇴 시 무효화
- CSRF: `SameSite=Lax`와 Spring Security CSRF 토큰(`XSRF-TOKEN` 쿠키 → `X-XSRF-TOKEN` 헤더)을 함께 쓴다. 로그인·재발급 요청도 확인한다.

### 4.1 이메일 로그인
1. `POST /api/auth/login` → 이메일·비밀번호 검증
2. 204 응답의 `Set-Cookie`로 두 토큰 발급
3. 이후 요청은 브라우저가 쿠키를 자동으로 전송

### 4.2 소셜 로그인 (카카오/네이버)
1. FE → `GET /oauth2/authorization/{kakao|naver}` 페이지 이동 (Next.js가 BE로 전달, Spring OAuth2 Client)
2. 제공자 인증 후 BE 콜백에서 사용자 조회/생성 (`provider` + `providerId`로 식별)
3. BE가 두 토큰 쿠키를 설정한 뒤 FE 화면으로 리다이렉트

### 4.3 재발급과 로그아웃
- 화면 요청: Access Token 쿠키가 없으면 Next.js `proxy.ts`가 렌더링 전에 `POST /api/auth/refresh`를 호출해 새 쿠키를 서버 렌더링과 브라우저에 반영
- 브라우저 API 요청: 401이면 `POST /api/auth/refresh` 후 원요청을 한 번 재시도
- 재발급 실패 시 로그인 화면으로 이동
- 로그아웃: BE가 Refresh Token을 무효화하고 두 쿠키를 삭제

## 5. AI 연동 설계

### 5.1 공통 원칙
- OpenAI 호출은 `ai` 패키지의 서비스 계층에 한정. 모델명·온도 등은 `application.yml` 설정값으로 관리
- 프롬프트에 **식별 정보(이메일·이름) 제외**, 금액·카테고리·날짜 등 필요한 데이터만 전달
- 사용자별 호출 횟수를 DB에 기록하고 한도 초과 시 `429` 응답
- 타임아웃·재시도 설정, 실패 시 사용자에게 재시도 안내

### 5.2 월간 리포트
```
요청 → statistics 서비스로 월 집계 생성
     (수입/지출/저축 합계, 카테고리별 금액·전월 대비 증감, 상위 지출, 예산·목표 달성률)
     → 집계 JSON + 시스템 프롬프트 → OpenAI
     → 구조화 응답(요약, 잘한 점, 개선점, 제안) → ai_report 테이블 저장 → 응답
```
- 원본 거래 전체가 아닌 **집계 데이터** 위주로 전달해 토큰 비용과 노출 정보 최소화
- 자동 생성(P1)은 `@Scheduled`로 매월 1일 실행

### 5.3 대화형 챗봇
- **Function Calling(Tool) 방식**: 모델이 필요한 데이터를 BE에 정의된 도구로 조회
  - 예: `getMonthlySummary(yearMonth)`, `getCategorySpending(from, to, category)`, `searchTransactions(...)`
  - 도구 실행 시 **로그인 사용자 ID를 서버에서 주입** → 다른 사용자 데이터 접근 불가 (모델이 userId를 지정하지 않음)
- 대화 이력은 `chat_session`, `chat_message`에 저장, 최근 N개 메시지만 컨텍스트로 전달
- 응답 스트리밍(P1)은 SSE(`text/event-stream`)

### 5.4 영수증 인식 (P1)
```
이미지 업로드 → 파일 저장 → 비전 지원 모델에 이미지 + 추출 스키마 전달
→ { storeName, date, totalAmount, items[], suggestedCategory } JSON
→ 거래 초안으로 FE에 반환 → 사용자 확인·수정 후 저장
```
- AI 결과는 **자동 저장하지 않음** (오인식 방지)

## 6. 엑셀/CSV 업로드 흐름
1. `POST /api/uploads/transactions` (multipart) → 파싱·검증만 수행, 저장하지 않음
2. 응답: 행별 파싱 결과 + 오류 사유 (미리보기)
3. FE 미리보기에서 수정·제외 후 `POST /api/transactions/bulk`로 확정 저장
- 템플릿 컬럼: 날짜, 유형(수입/지출/저축), 금액, 카테고리, 메모, 결제수단

## 7. 공통 규약

| 항목 | 규약 |
|---|---|
| API 경로 | `/api/**`, 리소스 복수형 (`/api/transactions`) |
| 응답 | 성공은 2xx + `{ data }`(본문이 없으면 204), 실패는 2xx 이외 + `{ code, message, details }`. `success` 필드 없이 HTTP 상태 코드로 판단. SSE·파일 다운로드·OAuth 리다이렉트는 감싸지 않음 ([BE 응답 문서](../../cashnest-backend/docs/api/01-response.md)) |
| 페이징 | `page`, `size` 쿼리 파라미터 |
| 금액 | `long` (원 단위), DB `BIGINT` |
| 날짜 | ISO-8601, Asia/Seoul |
| 설정 분리 | 비밀값은 환경변수(`.env`, 커밋 금지) |

## 8. 로컬 개발 환경
```
docker compose up -d postgres   # DB만 띄우고
./gradlew bootRun               # cashnest-backend (localhost:8080)
npm run dev                     # cashnest-frontend (localhost:3000, Next.js rewrites로 /api → 8080)
```
필요 환경변수: `BE_INTERNAL_URL`(FE에서 BE를 호출하는 주소), `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `OPENAI_API_KEY`,
`KAKAO_CLIENT_ID`, `KAKAO_CLIENT_SECRET`, `NAVER_CLIENT_ID`, `NAVER_CLIENT_SECRET`

## 9. 가정 / 미결 사항
| # | 내용 | 상태 |
|---|---|---|
| 1 | FE는 Next.js(App Router) + TypeScript를 사용 — FE 문서 참고 | 결정 |
| 2 | OpenAI 연동에 Spring AI 사용 — 직접 HTTP 호출(RestClient) 대비 Tool calling·스트리밍 지원이 장점, 대신 의존성 추가 | 가정 |
| 3 | 사용할 OpenAI 모델(텍스트/비전)은 비용·품질 비교 후 결정, 설정값으로 교체 가능 | 미정 |
| 4 | 영수증 이미지 저장은 로컬 볼륨, 클라우드 배포 시 오브젝트 스토리지(S3 등) 전환 | 가정 |
| 5 | 모노레포(`cashnest-backend/`, `cashnest-frontend/`) 구성 | 가정 |
| 6 | 클라우드 배포 구성은 범위 외 (추후 별도 문서) | 범위 외 |
| 7 | 로그아웃·탈퇴 후 남은 Access Token의 처리. 현재 [JWT 필터 설계](../../cashnest-backend/docs/security/01-cookie-auth.md)는 서명·만료만 검증하므로, 복사해 둔 토큰은 만료 전까지 통과한다 | 확인 필요 |
| 8 | 여러 기기에서 로그인할 때의 Refresh Token 저장·무효화 정책 | 확인 필요 |
