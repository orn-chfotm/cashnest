# CashNest 문서 인덱스

문서는 성격별 폴더에 둔다. 새 문서를 추가하면 아래 목록도 함께 갱신한다.

## 폴더 구조

| 폴더 | 용도 | 예시 |
|---|---|---|
| `project/` | 제품·설계 문서 (요구사항, 아키텍처, ERD, API 명세 등) | 요구사항 정의서, 아키텍처 |
| `ai-process/` | AI와 협업하는 작업 방식·규칙 (작업 절차, 프롬프트 가이드, 코딩 컨벤션 등) | 기능 구현 절차, 리뷰 체크리스트 |
| `ai-feedback/` | AI 작업 결과에 대한 피드백·회고 (잘된 점, 수정 요청, 재발 방지 규칙) | 날짜별 피드백 기록 |

새 성격의 문서가 생기면 폴더를 추가하고 이 표에 한 줄을 더한다.

## 파일 이름 규칙

- `project/`, `ai-process/`: `NN-주제.md` (NN = 읽는 순서, 예: `03-erd.md`)
- `ai-feedback/`: `YYYY-MM-DD-주제.md` (예: `2026-11-19-docs-structure.md`)
- 영문 소문자 + 하이픈(kebab-case)

## 문서 목록

### project/
- [01-requirements.md](project/01-requirements.md) — 요구사항 정의서 (기능/비기능, MVP 범위)
- [02-architecture.md](project/02-architecture.md) — 아키텍처, 기술 스택, 인증·AI 연동 설계

### ai-process/
- (없음)

### ai-feedback/
- (없음)
