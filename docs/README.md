# CashNest 문서 인덱스

문서는 성격별 폴더에 둔다. 새 문서를 추가하면 아래 목록도 함께 갱신한다.

## 폴더 구조

| 폴더 | 용도 | 예시 |
|---|---|---|
| `project/` | 제품·설계 문서 (요구사항, 아키텍처, ERD, API 명세 등) | 요구사항 정의서, 아키텍처 |
| `ai-process/` | AI와 협업하는 작업 방식·규칙 (작업 절차, 프롬프트 가이드, 코딩 컨벤션 등) | 기능 구현 절차, 리뷰 체크리스트 |
| `ai-feedback/` | AI 작업 결과에 대한 피드백·회고 (잘된 점, 수정 요청, 재발 방지 규칙) | 날짜별 피드백 기록 |

| `reports/` | 모든 역할이 작성하는 보고서 (`reports/<role>/YYYY-MM-DD-주제.md`) | 리뷰 보고서, 작업 완료 보고 |
| `artifacts/` | 모든 역할이 만드는 산출물 (`artifacts/<role>/...`) | 디자인 시안 |

`project/`, `ai-process/`, `ai-feedback/`, 이 README는 **CTO만 수정**한다(hook으로 강제). `reports/`, `artifacts/`는 모든 역할이 쓸 수 있고 개별 파일을 아래 목록에 등록하지 않는다. 자세한 규칙은 [ai-process/01-roles.md](ai-process/01-roles.md).

새 성격의 문서가 생기면 폴더를 추가하고 이 표에 한 줄을 더한다.

## 하위 프로젝트 문서

루트 `docs/`는 전체·공통 내용만 다룬다. BE/FE 기술 문서는 각 폴더에 있다.

- [cashnest-backend/docs/01-stack-and-structure.md](../cashnest-backend/docs/01-stack-and-structure.md) — BE 스택, 패키지 구조, 구현 규약
- [cashnest-frontend/docs/01-stack-and-structure.md](../cashnest-frontend/docs/01-stack-and-structure.md) — FE 스택, 디렉터리 구조, 구현 규약

## 파일 이름 규칙

- `project/`, `ai-process/`: `NN-주제.md` (NN = 읽는 순서, 예: `03-erd.md`)
- `ai-feedback/`: `YYYY-MM-DD-주제.md` (예: `2026-11-19-docs-structure.md`)
- 영문 소문자 + 하이픈(kebab-case)

## 문서 목록

### project/
- [01-requirements.md](project/01-requirements.md) — 요구사항 정의서 (기능/비기능, MVP 범위)
- [02-architecture.md](project/02-architecture.md) — 아키텍처, 기술 스택, 인증·AI 연동 설계

### ai-process/
- [01-roles.md](ai-process/01-roles.md) — 역할(CTO/PM/Design/PL/PA/Reviewer)과 쓰기 권한, 소통 규칙
- [02-workflow.md](ai-process/02-workflow.md) — 요청→기획→작업 분리→PA 구현→리뷰→통합 흐름, 브랜치 전략
- [03-step-feedback.md](ai-process/03-step-feedback.md) — 단계별 콜백 hook, 결과 블록 형식, 디자인 시안 채택 절차

### ai-feedback/
- (없음)
