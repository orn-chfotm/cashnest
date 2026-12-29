# CashNest 문서 인덱스

문서는 성격별 폴더에 둔다. 새 문서를 추가하면 아래 목록도 함께 갱신한다.

## 폴더 구조

| 폴더 | 용도 | 예시 |
|---|---|---|
| `project/` | 제품·설계 문서 (요구사항, 아키텍처, ERD, API 명세 등) | 요구사항 정의서, 아키텍처 |
| `ai-feedback/` | AI 작업 결과에 대한 피드백·회고 (잘된 점, 수정 요청, 재발 방지 규칙) | 날짜별 피드백 기록 |

| `reports/` | 모든 역할이 작성하는 보고서 (`reports/<role>/YYYY-MM-DD-주제.md`) | 리뷰 보고서, 작업 완료 보고 |
| `artifacts/` | 모든 역할이 만드는 산출물 (`artifacts/<role>/...`) | 디자인 시안 |

`project/`, `ai-feedback/`, 이 README는 역할 중 **CTO만, 사용자가 승인한 범위에서 수정**한다(hook으로 강제, [승인 절차](../.claude/docs/ai-process/04-cto-approval.md)). `reports/`, `artifacts/`는 모든 역할이 쓸 수 있고(CTO 제안 파일 `reports/cto/proposals/`는 제외) 개별 파일을 아래 목록에 등록하지 않는다. 자세한 규칙은 [역할과 권한](../.claude/docs/ai-process/01-roles.md).

역할과 작업 절차는 여러 프로젝트가 함께 쓰는 [.claude/docs/ai-process](../.claude/docs/ai-process/README.md)에 있다. 이 프로젝트에만 맞는 내용은 그곳에 넣지 않고 이 README나 `project/`에 둔다.

새 성격의 문서가 생기면 폴더를 추가하고 이 표에 한 줄을 더한다.

## 하위 프로젝트 문서

루트 `docs/`는 전체·공통 내용만 다룬다. BE/FE 기술 문서는 각 폴더에 있다.
구현 규칙은 한 파일에 모으지 않고 주제별 md로 나누며, 필요하면 디렉터리로 구분한다.

- [cashnest-backend/docs/01-stack-and-structure.md](../cashnest-backend/docs/01-stack-and-structure.md) — BE 스택, 패키지 구조, 구현 규약
  - [persistence/01-repository.md](../cashnest-backend/docs/persistence/01-repository.md) — JPA / QueryDSL Repository 분리, 쿼리 작성 규칙
  - [persistence/02-entity.md](../cashnest-backend/docs/persistence/02-entity.md) — Entity 생성·상태 변경 규칙
  - [dto/01-record.md](../cashnest-backend/docs/dto/01-record.md) — DTO record, 불변성, QueryDSL projection
  - [dto/02-conversion.md](../cashnest-backend/docs/dto/02-conversion.md) — DTO ↔ Entity 객체 변환
  - [dto/03-validation.md](../cashnest-backend/docs/dto/03-validation.md) — DTO 입력 검증 (jakarta.validation)
  - [exception/01-hierarchy.md](../cashnest-backend/docs/exception/01-hierarchy.md) — 커스텀 예외 구조
  - [exception/02-exception-code.md](../cashnest-backend/docs/exception/02-exception-code.md) — 공통·도메인 예외 코드 enum
  - [exception/03-handling.md](../cashnest-backend/docs/exception/03-handling.md) — GlobalExceptionHandler, Security 예외, 로그
  - [api/01-response.md](../cashnest-backend/docs/api/01-response.md) — 성공·실패·페이지 응답 형식, FE 처리
  - [api/02-swagger.md](../cashnest-backend/docs/api/02-swagger.md) — controller swagger 어노테이션, 공통 오류 응답, DTO @Schema
  - [comment/01-javadoc.md](../cashnest-backend/docs/comment/01-javadoc.md) — Javadoc 대상·내용, swagger 설명과 나누기
  - [injection/01-constructor.md](../cashnest-backend/docs/injection/01-constructor.md) — 생성자 주입, Lombok @RequiredArgsConstructor·@NoArgsConstructor 사용 범위
  - [security/01-cookie-auth.md](../cashnest-backend/docs/security/01-cookie-auth.md) — 인증 쿠키 발급, JWT 필터, CSRF
  - [ai/01-ai-call.md](../cashnest-backend/docs/ai/01-ai-call.md) — AI 클라이언트·실행기, 차감·취소 순서, 실패 503, 모의 구현, 로그 금지 항목
  - [upload/01-upload-processing.md](../cashnest-backend/docs/upload/01-upload-processing.md) — 업로드 상태 변경, 실행기와 대기 자리, 취소, 재시작 정리, 파일 읽기, AI 입출력 검사
  - [test/01-test.md](../cashnest-backend/docs/test/01-test.md) — BE 테스트 실행, 실제 DB, 필수 대상, 보안 필터 적용, 외부 HTTP 가짜 서버, 업로드의 뒤 처리
- [cashnest-frontend/docs/01-stack-and-structure.md](../cashnest-frontend/docs/01-stack-and-structure.md) — FE 스택, 디렉터리 구조, 구현 규약
  - [structure/01-directory.md](../cashnest-frontend/docs/structure/01-directory.md) — app·features·shared 구조, route group
  - [structure/02-naming.md](../cashnest-frontend/docs/structure/02-naming.md) — 파일·폴더·코드 이름 규칙
  - [component/01-server-client.md](../cashnest-frontend/docs/component/01-server-client.md) — Server / Client Component 구분
  - [component/02-view-logic.md](../cashnest-frontend/docs/component/02-view-logic.md) — view와 로직 분리 기준
  - [component/03-ui.md](../cashnest-frontend/docs/component/03-ui.md) — shadcn/ui, Tailwind CSS, 디자인 반영
  - [data/01-server-fetch.md](../cashnest-frontend/docs/data/01-server-fetch.md) — 첫 화면 서버 조회, URL 필터, 갱신
  - [data/02-client-request.md](../cashnest-frontend/docs/data/02-client-request.md) — Axios, useRequest, 브라우저 조회
  - [data/03-global-progress.md](../cashnest-frontend/docs/data/03-global-progress.md) — 전역 진행 바, 이동 감지, 요청 수
  - [data/04-file-upload.md](../cashnest-frontend/docs/data/04-file-upload.md) — 파일 전송과 크기 설정, 상태 주기적 조회, 업로드 오류 안내, 후보 저장
  - [form/01-validation.md](../cashnest-frontend/docs/form/01-validation.md) — useState 폼, 검증 함수, BE 검증 오류 표시
  - [error/01-handling.md](../cashnest-frontend/docs/error/01-handling.md) — 공통 alert, 서버 오류 화면
  - [auth/01-cookie-auth.md](../cashnest-frontend/docs/auth/01-cookie-auth.md) — 쿠키 인증, rewrites, proxy.ts, CSRF
  - [test/01-unit-test.md](../cashnest-frontend/docs/test/01-unit-test.md) — Vitest 단위 테스트 대상·작성 규칙
  - [roadmap/01-future-improvements.md](../cashnest-frontend/docs/roadmap/01-future-improvements.md) — FE 개선 후보와 검토 신호 (구현 규칙 아님)

## 작업 전 읽기 기준

- 공통: 루트 `CLAUDE.md`, 이 인덱스, 자기 역할 지침, [작업 절차 문서](../.claude/docs/ai-process/README.md) 1절에서 자기 역할이 읽을 절.
- PM·PL: 해당 기능의 요구사항·API 계약·데이터 모델과 기존 승인·진행 보고를 확인한다. 과거 보고의 미결 항목은 현재 상태로 확인한다.
- PA: 담당 영역 `CLAUDE.md`와 스택 문서, PL이 지정한 관련 계약·구현 규칙·테스트 문서를 읽는다. 변경 범위가 늘면 해당 주제 문서를 추가한다.
- Reviewer: 변경 diff와 관련 계약·구현·테스트 규칙, 검증 증거를 확인한다. CTO·Design도 요청 범위에 해당하는 설계·기술 문서를 선택한다.
- `ai-feedback/`는 인덱스에서 작업과 관련된 항목을 골라 확인한다. 같은 세션에서 이미 읽었고 변경되지 않은 문서는 재독하지 않는다. 새 세션에는 기준 커밋·필수 문서 경로·결정·남은 작업을 전달하고 관련 내용을 확인한다.
- 읽기 범위를 줄이는 것은 규칙 생략이 아니다. 관련 규칙을 찾을 수 없거나 충돌하면 해당 부분을 확인한다.

## 리뷰 기준

Reviewer가 변경 범위에 맞는 것을 골라 본다.

| 구분 | 문서 | 볼 것 |
|---|---|---|
| 공통 | `project/02-architecture.md` | 금액 long, 비밀값 커밋 금지, 도구 호출 시 userId 서버 주입 등 |
| API 계약 | `project/03-api-contract.md` | 경로, 요청·응답 필드, 상태 코드, 오류 코드, 인증·CSRF, 페이징·정렬, 통계 계산식이 계약과 같은지 |
| 데이터 모델 | `project/04-data-model.md` | 컬럼·제약·인덱스·소유 FK, 마이그레이션 번호와 topic이 문서와 같은지 |
| 영역별 | `cashnest-backend/docs/`, `cashnest-frontend/docs/` | 레이어 단방향, 연관관계 LAZY 등 구현 규약 |
| 주석 언어 | [05-code-language](../.claude/docs/ai-process/05-code-language.md) | BE·FE의 기존 영어 주석은 2026-12-22에 한글로 일괄 변환했다(FE 5c83987, BE 98e9539). diff에 보인 파일에 영어 문장 주석이 남아 있으면 지적한다. 구현자는 그 파일을 고치는 작업에서 한글로 바꾼다 |

## 필수 리뷰 대상

[작업 흐름](../.claude/docs/ai-process/02-workflow.md) 6절의 공통 대상(인증·보안, DB 마이그레이션, `.claude/`)에 더해 아래 업무를 바꾸면 테스트를 먼저 검토하고 리뷰에서 집중해 본다.

- 데이터 소유권 검증
- 금액 계산

## 로컬 실행

[아키텍처](project/02-architecture.md) 8절을 따른다. `cashnest-backend/.env`가 있는 메인 작업 폴더에서 DB(compose), BE(`local` 프로파일), FE를 실행하고, 테스트 계정(`admin@cashnest.local`)으로 수용 기준의 흐름을 HTTP 요청(쿠키·CSRF 헤더 포함)으로 확인한다. 쿠키 속성의 브라우저 동작은 사용자 검수 항목으로 넘긴다.

## 규칙 충돌

| 주제 | 기준 문서 |
|---|---|
| 프로젝트 공통·FE-BE 연동 | `docs/project/` |
| BE·FE 구현 | 각 영역의 `docs/` |
| 작업 절차 | `.claude/docs/ai-process/` |

기준 문서끼리 다르거나, 역할 지침(`.claude/agents/`)이 기준 문서와 다르거나, 과거 피드백(`ai-feedback/`)이 현재 규칙과 다르면 임의로 고르지 않고 어느 문서의 어느 부분이 다른지 보고한다.

## 검증 상태 표기

- `⚠ 검증 전`: 동작을 확인하지 못한 설계다. 예제(✅ 포함)를 그대로 구현해도 동작을 확인하기 전에는 완료로 보지 않는다.
- 해제: 사용한 버전, 확인 방법, 결과를 해당 문서에 남기고 CTO가 표기를 지운다.
- 표기가 없는 규칙은 확정 규칙이다. 실행 확인을 마쳤다는 뜻은 아니므로 구현 때의 빌드·테스트는 그대로 필요하다.

## 파일 이름 규칙

- `project/`: `NN-주제.md` (NN = 읽는 순서, 예: `03-erd.md`)
- `ai-feedback/`: `YYYY-MM-DD-주제.md` (예: `2026-11-19-docs-structure.md`)
- 영문 소문자 + 하이픈(kebab-case)

## 문서 목록

### project/
- [01-requirements.md](project/01-requirements.md) — 요구사항 정의서 (기능/비기능, MVP 범위)
- [02-architecture.md](project/02-architecture.md) — 아키텍처, 기술 스택, 인증·AI 연동 설계
- [03-api-contract.md](project/03-api-contract.md) — API 계약 (인증·카테고리·거래·통계·AI 공통·업로드의 요청·응답·오류·권한·계산식)
- [04-data-model.md](project/04-data-model.md) — 테이블·제약·인덱스·소유권·마이그레이션 순서

### ai-feedback/
- [2026-11-30-split-docs-by-topic.md](ai-feedback/2026-11-30-split-docs-by-topic.md) — 구현 규칙 문서는 주제별로 나누고 예시 코드를 넣는다
- [2026-12-14-no-commit-signature.md](ai-feedback/2026-12-14-no-commit-signature.md) — 커밋 메시지·PR 본문에 AI 서명(AI를 가리키는 Co-Authored-By 등)을 넣지 않는다. 사람의 서명은 허용
