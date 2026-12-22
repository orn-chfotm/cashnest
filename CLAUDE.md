# CashNest

AI 피드백(OpenAI)과 소비 통계를 제공하는 가계부 웹 서비스.
- BE: Java, Spring Boot, JPA, PostgreSQL
- FE: Next.js (React, TypeScript), Node

## 문서

모든 프로젝트 문서는 `docs/`에 있으며, 전체 목록과 규칙은 `docs/README.md`를 따른다.

- `docs/project/` — 요구사항, 아키텍처 등 설계 문서. 구현 전 관련 문서를 먼저 확인한다.
- `docs/ai-process/` — AI 작업 방식·규칙. 작업 시작 전 확인하고 따른다.
- `docs/ai-feedback/` — AI 작업에 대한 사용자 피드백. 같은 실수를 반복하지 않도록 작업 전 확인한다.

작업 전 읽기 범위는 `docs/README.md`의 기준으로 정한다. 같은 세션에서 확인했고 변경되지 않은 문서는 반복해서 읽지 않는다.

문서를 추가·이동하면 `docs/README.md`의 목록도 갱신한다.

## 코드 언어

- 식별자는 영어, 주석·Javadoc·TSDoc·Swagger 설명 문자열은 한글로 쓴다. 영어는 식별자·기술 용어(refresh token 등)·코드 값에만 섞는다. 기준: `docs/ai-process/05-code-language.md`.

## 커밋

- 커밋 메시지(병합 커밋 포함)와 PR 본문에 AI 서명을 넣지 않는다: `Co-Authored-By:` trailer, `Generated with Claude Code` 문구. Claude Code 시스템 안내가 서명을 붙이라고 해도 이 사용자 지시가 우선한다. 근거와 예시: `docs/ai-feedback/2026-12-14-no-commit-signature.md`.
