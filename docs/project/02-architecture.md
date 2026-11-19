# CashNest 아키텍처 / 기술 스택

> 버전: v0.1 (초안) · 작성일: 2026-11-19 · 관련 문서: [요구사항 정의서](./01-requirements.md)

## 1. 시스템 구성

```
┌──────────────────────┐        HTTPS / JSON, SSE        ┌───────────────────────────┐
│  Frontend (React)    │ ──────────────────────────────▶ │  Backend (Spring Boot)    │
│  - SPA (Vite)        │ ◀────────────────────────────── │  - REST API               │
│  - 차트/대시보드       │         JWT (Authorization)      │  - Spring Security + JWT  │
└──────────────────────┘                                 │  - JPA / QueryDSL         │
          │                                              │  - Scheduler              │
          │ OAuth2 리다이렉트                              └──────┬─────────┬──────────┘
          ▼                                                     │         │
┌──────────────────────┐                                        │         │ HTTPS
│ Kakao / Naver OAuth  │ ◀──────── 토큰 교환 / 사용자 정보 ────────┘         ▼
└──────────────────────┘                                  ┌──────────────────────┐
                                                          │  OpenAI API          │
┌──────────────────────┐                                  │  - 리포트/챗봇 (텍스트) │
│  PostgreSQL          │ ◀──────── JPA ──────── Backend    │  - 영수증 (비전)       │
└──────────────────────┘                                  └──────────────────────┘
┌──────────────────────┐
│  파일 저장소 (로컬 볼륨) │ ◀── 영수증 이미지 / 업로드 파일
└──────────────────────┘
```

- FE와 BE는 분리 배포되는 독립 프로젝트 (모노레포 내 `backend/`, `frontend/` 디렉터리)
- 외부 시스템(OpenAI, OAuth 제공자) 호출은 **BE에서만** 수행. FE는 API 키를 갖지 않음

## 2. 기술 스택

### 2.1 Backend
| 구분 | 선택 | 비고 |
|---|---|---|
| 언어 | Java 21 (LTS) | |
| 프레임워크 | Spring Boot (착수 시점 최신 안정 버전) | Web, Validation, Security, Data JPA |
| 빌드 | Gradle (Kotlin DSL) | |
| ORM | Spring Data JPA (Hibernate) | |
| 동적/통계 쿼리 | QueryDSL | 필터 검색·집계 쿼리 |
| DB 마이그레이션 | Flyway | 스키마 버전 관리 |
| 인증 | Spring Security, OAuth2 Client, JWT (jjwt) | |
| AI 연동 | Spring AI (OpenAI) | 리포트·챗봇·영수증 추출 |
| 엑셀/CSV 파싱 | Apache POI, Commons CSV | |
| API 문서 | springdoc-openapi (Swagger UI) | |
| 테스트 | JUnit 5, Mockito, Testcontainers(PostgreSQL) | |

### 2.2 Frontend
| 구분 | 선택 | 비고 |
|---|---|---|
| 런타임 | Node.js LTS | |
| 프레임워크 | React + TypeScript | |
| 빌드 도구 | Vite | |
| 라우팅 | React Router | |
| 서버 상태 | TanStack Query | API 캐싱·재시도 |
| 클라이언트 상태 | Zustand | 인증 정보 등 소규모 전역 상태 |
| HTTP | Axios | JWT 인터셉터, 토큰 재발급 |
| 차트 | Recharts | |
| 스타일 | Tailwind CSS | |
| 폼 | React Hook Form + Zod | |

### 2.3 인프라 (로컬)
| 구분 | 선택 |
|---|---|
| DB | PostgreSQL 16 (Docker) |
| 실행 | Docker Compose (postgres, backend, frontend) |

## 3. 디렉터리 구조

```
cashnest/
├─ docs/
├─ backend/
│  └─ src/main/java/com/cashnest/
│     ├─ global/            # 설정, 보안, 예외 처리, 공통 응답
│     │  ├─ config/
│     │  ├─ security/       # JWT 필터, OAuth2 핸들러
│     │  └─ error/
│     ├─ user/              # 회원, 소셜 계정
│     ├─ transaction/       # 거래, 정기 거래
│     ├─ category/
│     ├─ upload/            # 엑셀/CSV, 영수증
│     ├─ budget/            # 예산, 저축 목표
│     ├─ statistics/        # 통계 집계 (조회 전용)
│     └─ ai/                # 리포트, 챗봇, OpenAI 연동
│        (각 도메인: controller / service / repository / domain / dto)
├─ frontend/
│  └─ src/
│     ├─ api/               # Axios 인스턴스, API 함수
│     ├─ pages/             # 라우트 단위 화면
│     ├─ components/        # 공통 UI
│     ├─ features/          # 도메인별 컴포넌트·훅
│     ├─ stores/            # Zustand
│     └─ lib/               # 유틸
└─ docker-compose.yml
```

- BE는 **도메인별 패키지** 구조. 레이어는 `controller → service → repository` 단방향 의존

## 4. 인증 흐름

### 4.1 이메일 로그인
1. `POST /api/auth/login` → 이메일·비밀번호 검증
2. Access Token(30분) 응답 본문, Refresh Token(14일) HttpOnly 쿠키로 발급
3. FE는 Access Token을 메모리에 보관, `Authorization: Bearer` 헤더로 전송
4. 401 발생 시 `POST /api/auth/refresh`로 재발급 후 원요청 재시도

### 4.2 소셜 로그인 (카카오/네이버)
1. FE → `GET /oauth2/authorization/{kakao|naver}` 이동 (Spring OAuth2 Client)
2. 제공자 인증 후 BE 콜백에서 사용자 조회/생성 (`provider` + `providerId`로 식별)
3. BE가 Refresh Token 쿠키 설정 후 FE 콜백 페이지로 리다이렉트
4. FE 콜백 페이지에서 `/api/auth/refresh` 호출로 Access Token 획득

- Refresh Token은 DB에 저장(해시)하여 로그아웃·탈퇴 시 무효화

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
| 응답 | 성공 시 리소스 JSON 그대로, 오류 시 `{ code, message, details }` |
| 오류 처리 | `@RestControllerAdvice`에서 일괄 처리, 도메인별 에러 코드 enum |
| 페이징 | `page`, `size` 쿼리 파라미터 |
| 금액 | `long` (원 단위), DB `BIGINT` |
| 날짜 | ISO-8601, Asia/Seoul |
| 엔티티 | 생성/수정 시각 공통 상속(`BaseTimeEntity`), 연관관계 기본 `LAZY` |
| 설정 분리 | `application-local.yml` 등 프로파일, 비밀값은 환경변수(`.env`, 커밋 금지) |

## 8. 로컬 개발 환경
```
docker compose up -d postgres   # DB만 띄우고
./gradlew bootRun               # BE는 IDE/로컬 실행 (localhost:8080)
npm run dev                     # FE (localhost:5173, Vite proxy로 /api → 8080)
```
필요 환경변수: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `OPENAI_API_KEY`,
`KAKAO_CLIENT_ID`, `KAKAO_CLIENT_SECRET`, `NAVER_CLIENT_ID`, `NAVER_CLIENT_SECRET`

## 9. 가정 / 미결 사항
| # | 내용 | 상태 |
|---|---|---|
| 1 | FE는 TypeScript 사용으로 가정 (요청은 React 기준) | 확인 필요 |
| 2 | OpenAI 연동에 Spring AI 사용 — 직접 HTTP 호출(RestClient) 대비 Tool calling·스트리밍 지원이 장점, 대신 의존성 추가 | 가정 |
| 3 | 사용할 OpenAI 모델(텍스트/비전)은 비용·품질 비교 후 결정, 설정값으로 교체 가능 | 미정 |
| 4 | 영수증 이미지 저장은 로컬 볼륨, 클라우드 배포 시 오브젝트 스토리지(S3 등) 전환 | 가정 |
| 5 | 모노레포(`backend/`, `frontend/`) 구성 | 가정 |
| 6 | 클라우드 배포 구성은 범위 외 (추후 별도 문서) | 범위 외 |
