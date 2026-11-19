# 역할과 권한

> 정의 파일: `.claude/agents/<role>/<role>.md` · 권한 강제: `.claude/hooks/guard-protected.js`

사용자가 구현 요청과 최종 컨펌을 한다. 각 역할은 Claude Code 서브에이전트이며 필요할 때 호출한다.

## 역할

| 역할 | 책임 | 주 소통 상대 |
|---|---|---|
| CTO | 기술 분석, 보호 경로 문서 수정(독점) | 모든 역할(요청 시) |
| PM | 전체 기획 구성 분석, 구현 기획 작성 | Design, PL |
| Design | View 디자인, 디자인 산출물 | PM (기술 구현은 CTO와 함께) |
| PL | 기획 확인 → 작업 분리 → PA 호출, 구현 고려점 전달, 전체 기능 관리, 통합 브랜치 병합, Reviewer 호출 판단 | PM, PA, CTO, Reviewer |
| PA | 작업 단위 하나를 격리된 worktree에서 구현 | PL (필요 시 다른 PA) |
| Reviewer | 코드 리뷰(읽기 전용) | PL |

## 쓰기 권한

| 경로 | 수정 가능 |
|---|---|
| `docs/project/`, `docs/ai-process/`, `docs/ai-feedback/`, `docs/README.md`, `CLAUDE.md`, `.claude/`, `cashnest-backend/{CLAUDE.md,docs/}`, `cashnest-frontend/{CLAUDE.md,docs/}` | CTO(와 사용자)만. 다른 역할이 시도하면 hook이 차단한다 |
| `docs/reports/` | 모든 역할 (보고서) |
| `docs/artifacts/` | 모든 역할 (산출물, 예: `artifacts/design/`) |
| `cashnest-backend/src/`, `cashnest-frontend/src/` 등 코드 | PA (자기 작업 단위 범위만) |

## 문서 구성 원칙

- 루트 `CLAUDE.md`와 `docs/`는 프로젝트 전체·공통 내용(요구사항, 시스템 구성, 연동 흐름, 역할/워크플로)을 다룬다.
- BE/FE 기술 내용(스택, 내부 구조, 구현 규약)은 `cashnest-backend/`, `cashnest-frontend/`의 `CLAUDE.md`와 `docs/`에 둔다. 두 폴더는 같은 이름 규칙(`cashnest-<영역>/docs/`)을 쓴다.
- PA는 작업 전 루트 문서와 담당 영역의 `CLAUDE.md`·`docs/`를 함께 읽는다.

다른 역할이 보호 경로 변경이 필요하면 PL을 통해 CTO에게 요청한다.

## 소통 규칙

- 사용자 → PL/PM 등 호출은 메인 세션이 한다. PL은 PA·Reviewer·CTO를 직접 호출할 수 있다(서브에이전트 중첩 허용, 최대 3단계).
- PA는 자기 작업 단위만 작업한다. 다른 작업과 충돌 가능성(공유 파일, API 계약, DB 마이그레이션 번호)이 있으면 구현을 멈추고 PL과 소통한다. PA끼리의 직접 소통은 정보 확인 수준에 한하고, 계약 변경은 PL 승인이 필요하다.
- PA는 PM에 직접 보고하지 않고 PL과 소통한다. 기획 의문은 PL이 PM에게 중계한다.
- Reviewer 호출 시점은 PL이 판단한다.
