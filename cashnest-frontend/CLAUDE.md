# CashNest Frontend

Next.js (React, TypeScript), Node. 프로젝트 전체 규칙은 루트 `CLAUDE.md`와 `docs/`를 따른다.

- FE 기술 문서는 `docs/`에 있다. 작업 전 [docs/01-stack-and-structure.md](docs/01-stack-and-structure.md)와 아래 목록에서 작업에 해당하는 규칙 문서를 확인한다.
- 구현 규칙은 한 파일에 모으지 않고 주제별 md로 나누며, 필요하면 디렉터리로 구분한다.
- 이 폴더의 `CLAUDE.md`와 `docs/`는 CTO만 수정한다.
- 문서를 추가하면 이 파일의 목록도 갱신한다.

## 문서
- [01-stack-and-structure.md](docs/01-stack-and-structure.md) — 기술 스택, 디렉터리 구조, FE 구현 규약
- [structure/01-directory.md](docs/structure/01-directory.md) — app·features·shared 구조, route group
- [structure/02-naming.md](docs/structure/02-naming.md) — 파일·폴더·코드 이름 규칙
- [component/01-server-client.md](docs/component/01-server-client.md) — Server / Client Component 구분
- [component/02-view-logic.md](docs/component/02-view-logic.md) — view와 로직 분리 기준
- [component/03-ui.md](docs/component/03-ui.md) — shadcn/ui, Tailwind CSS, 디자인 반영
- [data/01-server-fetch.md](docs/data/01-server-fetch.md) — 첫 화면 서버 조회, URL 필터, 갱신
- [data/02-client-request.md](docs/data/02-client-request.md) — Axios, useRequest, 브라우저 조회
- [data/03-global-progress.md](docs/data/03-global-progress.md) — 전역 진행 바, 이동 감지, 요청 수
- [data/04-file-upload.md](docs/data/04-file-upload.md) — 파일 전송과 크기 설정, 상태 주기적 조회, 업로드 오류 안내, 후보 저장
- [form/01-validation.md](docs/form/01-validation.md) — useState 폼, 검증 함수, BE 검증 오류 표시
- [error/01-handling.md](docs/error/01-handling.md) — 공통 alert, 서버 오류 화면
- [auth/01-cookie-auth.md](docs/auth/01-cookie-auth.md) — 쿠키 인증, rewrites, proxy.ts, CSRF
- [test/01-unit-test.md](docs/test/01-unit-test.md) — Vitest 단위 테스트 대상·작성 규칙
- [roadmap/01-future-improvements.md](docs/roadmap/01-future-improvements.md) — FE 개선 후보와 검토 신호 (구현 규칙 아님)
