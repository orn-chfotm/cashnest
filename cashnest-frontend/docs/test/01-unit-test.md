# 단위 테스트 (Vitest)

- 설치(devDependencies): `vitest`, `@vitejs/plugin-react`, `jsdom`, `@testing-library/react`, `@testing-library/dom`. 버전은 project-setup에서 확인해 고른다.
- 설정: `vitest.config.ts`에 `environment: 'jsdom'`, React 플러그인, `@/` 경로 별칭(`resolve.alias`로 `src`).
- 스크립트: `"test": "vitest run"`. PA·PL의 test 증거는 `npm test`의 종료 코드와 결과다.
- 파일: 대상 파일 옆에 `<이름>.test.ts(x)`.
- 필수 대상:
  1. `features/*/schemas`·`lib`의 검증 함수: BE 제약과 같은 경계값(허용/거부)을 테스트한다.
  2. `shared/lib`·`features/*/lib`의 계산·표시 함수(금액, 날짜, 비율, null 표시).
  3. 로직이 있는 훅(`useRequest`, 폼 훅).
  4. 입력에 따라 표시가 바뀌는 Client Component.
- 대상 아님: async Server Component, `proxy.ts`·rewrites·쿠키 흐름(실제 BE가 필요하다. [쿠키 인증의 확인 목록](../auth/01-cookie-auth.md)으로 확인), 스냅샷 테스트.
- 실제 API를 호출하지 않는다. `vi.mock`으로 `features/*/api` 모듈을 대체하거나, 호출 함수를 인자로 받는 경우 테스트용 함수를 넘긴다.
- project-setup에서 설정과 함께 테스트를 1개 이상 만든다(테스트 파일이 없을 때 `vitest run`의 종료 코드는 확인 필요).

✅ 예: 비밀번호 검증 함수의 경계값 테스트(11자 거부, 12자 허용, 16자 허용, 17자 거부, 숫자 없음 거부, 특수문자 없음 거부)

❌ 예: 컴포넌트 스냅샷만 저장하는 테스트
