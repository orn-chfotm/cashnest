# Frontend 기술 스택 / 구조

> 상위 문서: [루트 아키텍처](../../docs/project/02-architecture.md) · 이 문서는 FE 기술 내용만 다룬다.

## 1. 기술 스택

| 구분 | 선택 | 비고 |
|---|---|---|
| 런타임 | Node.js LTS | 서버 렌더링 실행 |
| 프레임워크 | Next.js (App Router) + React + TypeScript | 빌드와 라우팅 포함 |
| 첫 화면 조회 | Server Component + `fetch` | 캐시하지 않음 |
| 브라우저 HTTP | Axios | CSRF 헤더, 401 재발급 |
| 상태 관리 | React 기본 기능(`useState`, `useRef`) + 커스텀 훅 | 상태 관리 라이브러리 없음 |
| 차트 | Recharts | Client Component |
| 스타일·UI | Tailwind CSS, shadcn/ui | |
| 폼·검증 | React `useState` + 검증 함수 | 폼·검증 라이브러리 없음 |
| 테스트 | Vitest, React Testing Library, jsdom | 함수·훅·Client Component 단위 테스트 |

테스트 규칙은 [test/01-unit-test.md](test/01-unit-test.md)를 따른다.

상태 관리·폼 라이브러리는 쓰지 않는다. React와 Axios로 처리한다. FE는 점차 발전시키며, 제외한 도구는 [개선 후보](roadmap/01-future-improvements.md)에 기록해 두고 추후 검토한다.

### 라이브러리 도입 절차
위 표에 없는 라이브러리(상태 관리, 데이터 조회, 폼·검증 등)는 바로 설치하지 않는다.
1. 필요한 상황과 지금 방식의 문제를 CTO에게 전달한다.
2. CTO가 기술 검증을 한다: 해결하려는 문제, 라이브러리 없이 해결하는 방법, 후보와 트레이드오프, 서버 렌더링 호환성, 학습 비용, 바뀌는 문서와 코드.
3. CTO가 추천안을 사용자에게 보고하고, **사용자가 승인한 뒤** 도입한다.

## 2. 디렉터리 구조

```
cashnest-frontend/
├─ docs/
└─ src/
   ├─ app/               # 주소, 레이아웃, 조립
   ├─ features/          # 도메인별 api, components, hooks, schemas, lib, types
   ├─ shared/            # api, hooks, lib, ui(shadcn)
   └─ proxy.ts           # 화면 요청 전 토큰 재발급
```

상세: [structure/01-directory.md](structure/01-directory.md)

## 3. FE 구현 규약

- 첫 화면 데이터는 Node 서버에서 조회해 Server Component로 그린다. 상호작용이 필요한 부분만 `'use client'`를 쓴다.
- 로그인 토큰은 BE가 발급한 `HttpOnly` 쿠키에만 둔다. 브라우저 JavaScript는 토큰을 읽거나 저장하지 않는다. Next.js 서버 코드의 쿠키 처리 범위는 [쿠키 인증 규칙 1](auth/01-cookie-auth.md)을 따른다.
- FE는 외부 API 키를 갖지 않는다. 외부 호출은 BE를 통한다.
- API 응답은 HTTP 상태 코드로 판단한다. 2xx는 성공(`data` 사용)이다. 브라우저 요청의 실패는 공통 함수에서 `message`를 alert하고, 폼의 입력 오류는 입력창 아래에 표시한다.

주제별 상세 규칙:
- [structure/01-directory.md](structure/01-directory.md) — app·features·shared 구조, route group
- [structure/02-naming.md](structure/02-naming.md) — 파일·폴더·코드 이름 규칙
- [component/01-server-client.md](component/01-server-client.md) — Server / Client Component 구분
- [component/02-view-logic.md](component/02-view-logic.md) — view와 로직 분리 기준
- [component/03-ui.md](component/03-ui.md) — shadcn/ui, Tailwind CSS, 디자인 반영
- [data/01-server-fetch.md](data/01-server-fetch.md) — 첫 화면 서버 조회, URL 필터, 갱신
- [data/02-client-request.md](data/02-client-request.md) — Axios, useRequest, 브라우저 조회
- [form/01-validation.md](form/01-validation.md) — useState 폼, 검증 함수, BE 검증 오류 표시
- [error/01-handling.md](error/01-handling.md) — 공통 alert, 서버 오류 화면
- [auth/01-cookie-auth.md](auth/01-cookie-auth.md) — 쿠키 인증, rewrites, proxy.ts, CSRF
- [test/01-unit-test.md](test/01-unit-test.md) — Vitest 단위 테스트 대상·작성 규칙

## 4. 로컬 실행

```
npm run dev    # 127.0.0.1:3000 (next dev -H 127.0.0.1), rewrites로 /api → BE_INTERNAL_URL
```

- `BE_INTERNAL_URL=http://127.0.0.1:8080`은 `cashnest-frontend/.env.local`에 둔다. 값은 [루트 아키텍처 §8](../../docs/project/02-architecture.md)을 따른다.
