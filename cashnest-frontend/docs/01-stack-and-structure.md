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
| 스타일·UI | Tailwind CSS, shadcn/ui | shadcn/ui 스타일 base-nova (Base UI 기반) |
| 폼·검증 | React `useState` + 검증 함수 | 폼·검증 라이브러리 없음 |
| 테스트 | Vitest, React Testing Library, jsdom | 함수·훅·Client Component 단위 테스트 |

테스트 규칙은 [test/01-unit-test.md](test/01-unit-test.md)를 따른다.

상태 관리·폼 라이브러리는 쓰지 않는다. React와 Axios로 처리한다. FE는 점차 발전시키며, 제외한 도구는 [개선 후보](roadmap/01-future-improvements.md)에 기록해 두고 추후 검토한다.

shadcn/ui 초기화(`shadcn init`, 스타일 `base-nova`)가 설치한 `@base-ui/react`, `class-variance-authority`, `cn`, `lucide-react`, `shadcn`, `tw-animate-css`는 shadcn/ui의 일부로 본다. 이후 shadcn 컴포넌트가 이 밖의 라이브러리를 설치하면 아래 라이브러리 도입 절차를 거친다.

### 라이브러리 도입 절차
위 표에 없는 라이브러리(상태 관리, 데이터 조회, 폼·검증 등)는 바로 설치하지 않는다.
1. 필요한 상황과 지금 방식의 문제를 CTO에게 전달한다.
2. CTO가 기술 검증을 한다: 해결하려는 문제, 라이브러리 없이 해결하는 방법, 후보와 트레이드오프, 서버 렌더링 호환성, 학습 비용, 바뀌는 문서와 코드.
3. CTO가 추천안을 사용자에게 보고하고, **사용자가 승인한 뒤** 도입한다.

### 고른 버전 (project-setup, 2026-12-01)

`package.json`에 범위(`^`) 없이 고정하며 `package-lock.json`과 같다.

| 패키지 | 버전 |
|---|---|
| next | 16.4.6 |
| react, react-dom | 19.3.1 |
| typescript | 6.0.3 |
| tailwindcss, @tailwindcss/turbopack | 4.3.5 |
| shadcn | 4.23.1 |
| @base-ui/react | 1.9.0 |
| class-variance-authority | 0.7.1 |
| cn | 0.5.2 |
| lucide-react | 1.84.0 |
| tw-animate-css | 1.4.0 |
| axios | 1.23.0 |
| server-only | 0.0.1 |
| recharts | 3.11.3 |
| react-is | 19.3.1 |
| vitest | 5.1.2 |
| @vitejs/plugin-react | 6.3.0 |
| jsdom | 31.0.1 |
| @testing-library/react | 16.3.3 |
| @testing-library/dom | 10.4.2 |

- 확인 환경: Node 24.17.0, npm 11.13.0. jsdom 31은 Node `^22.22.2 || ^24.15.0 || >=26.0.0`이 필요하다.
- `package-lock.json`은 npm 11 이상으로 만든다. npm 10은 플랫폼 바이너리 항목의 `"libc"` 필드를 지워 기능과 무관한 lock 변경이 생긴다. `npm -v`가 10이면 `npx -y npm@11 install`처럼 npm 11로 실행한다(Node 22.9 이상에서 동작).
- npm 10이 이미 `"libc"`를 지운 lock은 npm 11로 다시 install해도 채워지지 않는다(npm 11은 lock에 있는 항목을 그대로 믿는다). 복구는 libc가 있던 마지막 커밋의 lock을 `git restore --source=<커밋> -- package-lock.json`으로 되살린 뒤 `npx -y npm@11 install --package-lock-only`로 다시 계산한다. package.json은 바꾸지 않으며, 그 뒤 추가된 의존성은 이 install이 다시 넣는다. 결과 diff가 `"libc"` 줄 추가뿐인지 확인한다.
- TypeScript: 조사 당시 최신 7.x는 Next.js 16.4.6이 `experimental.useTypeScriptCli` 없이 지원하지 않아 6.0.3을 골랐다(7.x 빌드는 시험하지 않음). 올릴 때 Next.js 지원을 먼저 확인한다.
- Recharts(dashboard, 2026-12-26 추가, 확인 환경 Node 22.24.0, npm 10.9.9): Recharts는 `react-is`를 peer dependency로 요구하며 설치된 `react`와 같은 버전이어야 한다. 지정하지 않으면 npm이 테스트 도구(`@testing-library/dom`)가 쓰는 `react-is` 17.0.2를 함께 써서 React 19의 Fragment를 인식하지 못한다(Fragment로 감싼 `Cell`의 색이 회색으로 나옴). 그래서 `react-is`를 `react`와 같은 버전으로 고정하고, `react`를 올릴 때 함께 올린다.
- axios(2026-12-26, 1.21.1 → 1.23.0): 보안 권고 GHSA-26pv-57r2-4g6r(1.22.0 미만, slash-only `baseURL`에서 `allowAbsoluteUrls`를 우회해 다른 호스트로 요청이 나감) 대응. `client.ts`는 `baseURL`을 쓰지 않아 실제 영향은 없었다. `baseURL`을 추가할 때는 `/`처럼 슬래시만 있는 값 대신 `/api` 같은 경로를 쓴다.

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
- 주석·TSDoc은 한글로 쓴다. 영어는 식별자·기술 용어에만 섞는다([기준](../../.claude/docs/ai-process/05-code-language.md)).

주제별 상세 규칙:
- [structure/01-directory.md](structure/01-directory.md) — app·features·shared 구조, route group
- [structure/02-naming.md](structure/02-naming.md) — 파일·폴더·코드 이름 규칙
- [component/01-server-client.md](component/01-server-client.md) — Server / Client Component 구분
- [component/02-view-logic.md](component/02-view-logic.md) — view와 로직 분리 기준
- [component/03-ui.md](component/03-ui.md) — shadcn/ui, Tailwind CSS, 디자인 반영
- [data/01-server-fetch.md](data/01-server-fetch.md) — 첫 화면 서버 조회, URL 필터, 갱신
- [data/02-client-request.md](data/02-client-request.md) — Axios, useRequest, 브라우저 조회
- [data/04-file-upload.md](data/04-file-upload.md) — 파일 전송과 크기 설정, 상태 주기적 조회, 업로드 오류 안내, 후보 저장
- [form/01-validation.md](form/01-validation.md) — useState 폼, 검증 함수, BE 검증 오류 표시
- [error/01-handling.md](error/01-handling.md) — 공통 alert, 서버 오류 화면
- [auth/01-cookie-auth.md](auth/01-cookie-auth.md) — 쿠키 인증, rewrites, proxy.ts, CSRF
- [test/01-unit-test.md](test/01-unit-test.md) — Vitest 단위 테스트 대상·작성 규칙

## 4. 로컬 실행

```
npm run dev    # 127.0.0.1:3000 (next dev -H 127.0.0.1), rewrites로 /api → BE_INTERNAL_URL
```

- `BE_INTERNAL_URL=http://127.0.0.1:8080`은 `cashnest-frontend/.env.local`에 둔다. 값은 [루트 아키텍처 §8](../../docs/project/02-architecture.md)을 따른다.
- `npm run build`에도 `BE_INTERNAL_URL`이 필요하다(`.env.local` 또는 명령의 환경변수). 없으면 빌드가 실패한다(종료 1, `Invalid rewrite found`, 대상 `undefined/api/:path*`). PA worktree처럼 `.env.local`이 없는 곳에서는 `BE_INTERNAL_URL=http://127.0.0.1:8080 npm run build`로 실행한다.
- rewrites 대상 주소는 빌드 결과(`.next/routes-manifest.json`)에 기록된다. 서버 조회(`serverGet`)는 실행할 때의 `BE_INTERNAL_URL`을 읽으므로 빌드와 실행에 같은 값을 쓴다. 빌드 뒤 값을 바꿔 `next start`할 때의 동작은 확인하지 않았다.
- `next.config.ts`에 `agentRules: false`를 둔다. 켜져 있으면 `next dev`가 AI 에이전트를 감지할 때 `AGENTS.md`를 만든다. 이 프로젝트의 에이전트 지침은 `CLAUDE.md`와 `docs/`다. 설치된 Next.js 버전의 API는 `node_modules/next/dist/docs/`에서 확인할 수 있다.
