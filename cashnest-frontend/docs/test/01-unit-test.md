# 단위 테스트 (Vitest)

- 설치(devDependencies): `vitest`, `@vitejs/plugin-react`, `jsdom`, `@testing-library/react`, `@testing-library/dom`. 버전은 [스택 문서의 고른 버전](../01-stack-and-structure.md)을 따른다.
- 설정: `vitest.config.ts`에 `environment: 'jsdom'`, React 플러그인, `@/` 경로 별칭(`resolve.alias`로 `src`).
- 스크립트: `"test": "vitest run"`. PA·PL의 test 증거는 `npm test`의 종료 코드와 결과다.
- 파일: 대상 파일 옆에 `<이름>.test.ts(x)`.
- 필수 대상:
  1. `features/*/schemas`·`lib`의 검증 함수: BE 제약과 같은 경계값(허용/거부)을 테스트한다.
  2. `shared/lib`·`features/*/lib`의 계산·표시 함수(금액, 날짜, 비율, null 표시).
  3. 로직이 있는 훅(`useRequest`, 폼 훅).
  4. 입력에 따라 표시가 바뀌는 Client Component.
  5. 스켈레톤 view(`*Skeleton.view.tsx`): `role="status"` 하나와 문구 "불러오는 중입니다."가 있는지, 블록 영역이 `aria-hidden`인지 확인한다. 블록 개수·클래스·스냅샷은 확인하지 않는다.
- 대상 아님: async Server Component, `proxy.ts`·rewrites·쿠키 흐름(실제 BE가 필요하다. [쿠키 인증의 확인 목록](../auth/01-cookie-auth.md)으로 확인), 스냅샷 테스트.
- 차트(Recharts): jsdom은 크기를 재지 못해 `ResponsiveContainer`·`responsive` 차트를 그리지 않을 수 있다. 응답 → 차트 입력 변환과 표기는 순수 함수로 테스트한다. 차트 view를 렌더해 확인할 때는 고정 `width`·`height`로 그리거나, 차트와 같은 값을 보여 주는 목록·표 텍스트를 확인한다.
- 실제 API를 호출하지 않는다. `vi.mock`으로 `features/*/api` 모듈을 대체하거나, 호출 함수를 인자로 받는 경우 테스트용 함수를 넘긴다.

✅ 예: 비밀번호 검증 함수의 경계값 테스트(11자 거부, 12자 허용, 16자 허용, 17자 거부, 숫자 없음 거부, 특수문자 없음 거부)

❌ 예: 컴포넌트 스냅샷만 저장하는 테스트
