# Frontend 기술 스택 / 구조

> 상위 문서: [루트 아키텍처](../../docs/project/02-architecture.md) · 이 문서는 FE 기술 내용만 다룬다.

## 1. 기술 스택

| 구분 | 선택 | 비고 |
|---|---|---|
| 런타임 | Node.js LTS | |
| 프레임워크 | React + TypeScript | TypeScript는 가정 (확인 필요) |
| 빌드 도구 | Vite | |
| 라우팅 | React Router | |
| 서버 상태 | TanStack Query | API 캐싱·재시도 |
| 클라이언트 상태 | Zustand | 인증 정보 등 소규모 전역 상태 |
| HTTP | Axios | JWT 인터셉터, 토큰 재발급 |
| 차트 | Recharts | |
| 스타일 | Tailwind CSS | |
| 폼 | React Hook Form + Zod | |

## 2. 디렉터리 구조

```
cashnest-frontend/
├─ docs/
└─ src/
   ├─ api/               # Axios 인스턴스, API 함수
   ├─ pages/             # 라우트 단위 화면
   ├─ components/        # 공통 UI
   ├─ features/          # 도메인별 컴포넌트·훅
   ├─ stores/            # Zustand
   └─ lib/               # 유틸
```

## 3. FE 구현 규약

- Access Token은 메모리에 보관하고 `Authorization: Bearer` 헤더로 전송, 401 시 `/api/auth/refresh` 후 원요청 재시도 (인증 흐름은 루트 아키텍처 참고)
- FE는 외부 API 키를 갖지 않는다. 외부 호출은 BE를 통한다.
- API 응답은 HTTP 상태 코드로 판단한다. 2xx는 성공(`data` 사용), 그 외에는 `message`를 alert한다(필요하면 `code`로 분기해 FE 문구 사용). 형식과 예시는 [BE 응답 문서](../../cashnest-backend/docs/api/01-response.md) 참고

## 4. 로컬 실행

```
npm run dev    # localhost:5173, Vite proxy로 /api → 8080
```
