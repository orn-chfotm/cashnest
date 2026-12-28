# 작업 재시작 이력 (2026-12-28)

> **이 문서는 지난 기록이다.** ai-base가 끝난 뒤의 현재 상태와 다음 작업은 [2026-12-28-ai-base-handoff.md](2026-12-28-ai-base-handoff.md)를 읽는다.

세션을 다시 시작할 때 이 문서부터 읽는다. 작성: 메인 세션.

## 1. 현재 위치

- 브랜치: `develop-ai-base` (develop `2bbff7e`에서 분기, origin에 push함). 리뷰 전이라 `develop`에 병합하지 않았다.
- `develop` = `origin/develop` = `2bbff7e`.
- 진행 단계: **ai-base topic의 CTO 단계. 제안 11건 작성 완료, 사용자 승인 대기.**
  - 대상 보호 문서는 아직 수정하지 않았다. 제안 폴더(`proposal.json`)만 커밋했다(`decision.json` 없음).

## 2. 완료된 것 (2026-12-26~27)

| 내용 | 결과 |
|---|---|
| 1차 범위(project-setup → auth → category → ledger → dashboard) | 완료, develop 병합 |
| dashboard 로딩(전역 진행 바·스켈레톤), 리뷰 수정, lock libc 복구 문서 | develop `32bb32f` |
| axios 1.21.1 → 1.23.0 (GHSA-26pv-57r2-4g6r, 실제 영향 없음) | develop `84edf06`, 리뷰 0/0 |
| 2차 로드맵 확정, 요구사항 §7.2·UPL-09~11·§8 #2·#5·#7·#10 반영, ai-base 기획 확정 | develop `2bbff7e`, 재리뷰 0/0 |

## 3. 2차 범위와 사용자 결정 요약

근거 문서: [2차 로드맵](./2026-12-27-phase2-roadmap.md), [ai-base 기획](./2026-12-27-ai-base.md), [요구사항 §7.2·§8](../../project/01-requirements.md).

- 순서: **ai-base → upload → ai-report → ai-chat → social-auth**.
- OpenAI 키 없음: AI는 모의(mock) 구현으로만 검증. OpenAI 구현은 `⚠ 검증 전`. 소셜 로그인도 모의 검증 기본.
- upload: 영수증 사진(UPL-05~07 앞당김)·엑셀/CSV·구매 목록 텍스트 파일 → 등록 후보 목록 → 사용자 확인 후 저장. 템플릿 엑셀은 규칙, 다른 양식은 AI. 중복은 AI가 '중복 의심'과 이유만 표시하고 기본 포함.
- AI 호출 한도: 업로드 스캔 일 20, 리포트 월 5, 챗봇 일 30(설정값, Asia/Seoul). 요청 시작 때 원자적 차감, AI 실패 시 취소, 초과 429.
- ai-base 결정 A1~A5 (모두 권장안): local·테스트 mock 고정 / 503 `AI_UNAVAILABLE`·429 `AI_USAGE_LIMIT_EXCEEDED` / `GET /api/ai/usages` 포함 / 안내 문구 "AI가 만든 참고 정보이며 재무 자문이 아닙니다." / OpenAI 구현은 로컬 가짜 HTTP 서버로 검증.

## 4. 승인 대기 중인 CTO 제안 11건 (`docs/reports/cto/proposals/`)

| id | blocking | 핵심 |
|---|---|---|
| `ai-spring-ai-composition` | O | 기존 `spring-ai-openai` 2.1.0만, `OpenAiChatModel` 직접 구성, `maxRetries(0)`·timeout 명시, 키 검사 직접 |
| `ai-provider-switch` | O | `cashnest.ai.provider`(mock/openai)·`cashnest.ai.openai.*`·`cashnest.ai.limits.*`, 공통 mock·prod openai, 테스트 system property로 mock 고정 |
| `ai-default-model` | X | 기본 모델 `gpt-4o-mini`(가정) |
| `ai-call-rules-doc` | X | 새 문서 `cashnest-backend/docs/ai/01-ai-call.md`, `AiCallException` 예외 허용 |
| `ai-fake-http-server` | O | JDK `HttpServer`, 127.0.0.1 0번 포트 |
| `data-model-ai-usages` | O | `ai_usages`(user_id, feature CHECK, period_start, used_count), `V5__create_ai_usages.sql` |
| `ai-usage-atomic-update` | O | QueryDSL 조건부 UPDATE, 행 생성은 별도 트랜잭션·유일 위반 시 1회 재시도. `data-model-ai-usages` 다음에 적용 |
| `contract-ai-common` | O | 계약 §7 AI 공통 절, `period` 필드, 빈 결과 = 본문 없음·변환 null(0건 판단은 upload), 성공 후 오류는 차감 유지 |
| `exception-status-503` | O | 예외 코드 상태 표에 503 |
| `ai-failure-no-cause` | O | AI 실패 예외에 cause 미부착(원문 로그 방지) |
| `requirements-7-2-limit-wording` | X | 요구사항 §7.2 문구를 "한도 수치는 §8 #5" 로(로드맵 리뷰 권장 1) |

사용자에게 알린 주의점: `data-model-ai-usages`의 feature CHECK 때문에 새 AI 기능 추가 시 마이그레이션 필요(기획 L1 '설정 한 줄'과 다름).

## 5. 재시작 절차

1. 6절대로 브랜치를 받는다.
2. 사용자에게 제안 11건 승인 여부를 묻는다(위 4절, 대안은 각 `proposal.json`의 `alternatives`).
3. 승인되면 메인 세션이 각 제안 폴더에 `decision.json`을 쓰고, CTO가 적용한다. hook이 `result.json`을 쓴 뒤 **대상 파일과 제안 폴더를 한 커밋**으로 남긴다.
4. PL 호출(`task: ai-base`, `design: none`). PA1: 사용량(V5, 429, 사용량 조회 API). PA2: AI 클라이언트·모의/OpenAI 구현·503·실행기. 둘 다 test-first. CTO의 PL 고려점 12개는 CTO 보고에 있었고 요점은 다음과 같다.
   - `apiKey`·`baseUrl`은 항상 설정값으로 주입(null이면 SDK가 환경변수를 읽고, 빈 문자열이면 인증 없이 기동).
   - 키 없음 테스트는 `api-key`를 빈 값으로 명시(셸 `OPENAI_API_KEY` 영향 차단).
   - OpenAI의 429도 우리 응답은 503.
   - 차감·취소·행 생성은 다른 Bean의 `REQUIRES_NEW` 메서드. 조건부 UPDATE에 Repository 규칙 8 적용.
   - `OPENAI_LOG` 미사용, `com.openai`·`org.springframework.ai` DEBUG 금지.
   - `build.gradle.kts`의 영어 주석은 고칠 때 한글로.
   - `cashnest.ai.limits` enum Map 키 binding 테스트.
   - JSON_SCHEMA strict 수용 여부는 실제 호출 검수 항목.
   - `.env.example`에 `OPENAI_API_KEY=` 추가는 PL 판단.
   - Spring AI 2.1.0 유지(2.1.1 있음).
5. 통합 → 로컬 실행 확인(BE 포트는 6절 4번 기준, local, 키 없이, V5 적용·`/api/ai/usages` 200) → Reviewer → 사용자 승인 후 develop 병합·push.
6. upload topic으로 넘길 것: FE `HttpStatus` 상수에 503 없음, 업로드 1회 AI 2회 호출 시 Next.js rewrites 프록시 시간 제한.

## 6. 다른 컴퓨터에서 이어 받기

AI 메모리(Claude Code 로컬 memory)는 컴퓨터 사이에 옮겨지지 않으므로 이 문서가 유일한 이어 받기 기록이다.

1. `git fetch origin && git checkout develop-ai-base` (처음이면 `git clone` 후 같은 명령).
2. Claude Code 세션에서 "docs/reports/pm/2026-12-28-session-handoff.md 읽고 이어서 진행"이라고 요청한다.
3. 로컬 환경 준비(구현·실행 단계에서 필요. 기준: [아키텍처 §8](../../project/02-architecture.md)):
   - `cashnest-backend/.env.example` → `cashnest-backend/.env`, `cashnest-frontend/.env.example` → `cashnest-frontend/.env.local`로 복사해 그 컴퓨터에서 값을 채운다(커밋 금지).
   - `cashnest-backend` 폴더에서 `docker compose up -d postgres`(127.0.0.1:5433).
   - FE는 `cashnest-frontend`에서 `npx -y npm@11 ci`.
4. 포트: 아래 7절의 8081/3001 규칙은 **원래 PC(macOS)에서 다른 프로젝트가 8080/3000을 쓰기 때문**이다. 새 컴퓨터에서는 `lsof`/`netstat`로 8080·3000·5433 사용 여부를 먼저 확인하고, 비어 있으면 기본 포트를 써도 된다. 어느 경우든 repo 설정 파일은 바꾸지 않고 실행 인자로만 바꾼다.
5. 새 컴퓨터가 Windows이면 8절의 디자인 캡처 hook Windows 확인(D1)을 먼저 사용자에게 알린다.

## 7. 환경 규칙 (변경 금지)

- 원래 PC의 8080/3000은 다른 프로젝트(policy-chat)가 쓴다. 실행은 BE 8081, FE 3001(`BE_INTERNAL_URL=http://127.0.0.1:8081`)로 **실행 인자만** 바꾼다. repo 설정·`.env`·`.env.local`은 바꾸지 않는다. 다른 프로젝트의 프로세스·컨테이너는 건드리지 않는다.
- DB 컨테이너 `cashnest-postgres`(127.0.0.1:5433).
- lock 파일은 npm 11로 계산하고 `"libc"` 줄(34개) 유지를 확인한다.
- 커밋·PR에 AI 서명을 넣지 않는다. develop·main 병합과 push는 사용자 확인 후.

## 8. 사용자에게 나중에 알릴 확인 항목

- 디자인 캡처 hook의 Windows 확인(CTO 제안 `design-capture-macos-browser`, verifying).
- 브라우저 확인: 전역 진행 바가 나타났다 사라지는지, access token 만료 시 401 → 재발급 → 재시도(axios 1.23.0 이후).
- 남은 미결: ledger 1·2차 리뷰 권장 사항.
