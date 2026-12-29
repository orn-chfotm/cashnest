# 전역 진행 바 (페이지 이동·브라우저 요청)

> `import`와 규칙에 무관한 코드는 생략했다(`// ...`).

관련 문서: [서버 조회](01-server-fetch.md) · [브라우저 요청](02-client-request.md) · [쿠키 인증](../auth/01-cookie-auth.md)

## 핵심 규칙
1. 진행 바는 루트 `app/layout.tsx`에 하나만 둔다. 화면별 진행 바를 만들지 않는다. 본문 조회 중 표시는 `loading.tsx` 스켈레톤이 맡는다([서버 조회 규칙 4](01-server-fetch.md)). 버튼의 제출 중 비활성화(`useRequest`의 `isPending`)는 그대로 쓴다.
2. 진행 바는 '이동 중이거나 `api` 요청이 1개 이상'일 때 켜진다.
3. 이동 감지는 `src/instrumentation-client.ts`의 `onRouterTransitionStart`와 `useOptimistic`으로 한다. 대상: Link, `router.push`·`replace`, 브라우저 뒤로·앞으로, `router.refresh()`(아래 4).
4. `router.refresh()`는 `useRouter()`가 아니라 `shared/hooks`의 `useAppRouter()`로 부른다(refresh만 진행 표시 transition으로 감싸고 push·replace·back은 그대로 넘긴다).
5. 요청 수는 `shared/api/client.ts`의 `api` interceptor가 센다. 늘리는 interceptor는 request에, 줄이는 interceptor는 response의 성공·실패 모두에 등록하며, 줄이는 interceptor는 401 재발급 interceptor 뒤에 등록한다. 새 Axios 인스턴스를 만들지 않는다(재발급용 `refreshClient` 제외). 사용자가 시작하지 않은 주기적 조회는 요청 설정에 `_background: true`를 주고, 늘리는 interceptor와 줄이는 interceptor가 모두 건너뛴다([파일 업로드와 상태 조회](04-file-upload.md) 규칙 4). 사용자가 누른 요청에는 쓰지 않는다.
6. 표시 지연 200ms, 최소 표시 500ms(채택 시안 dashboard-loading B안). 켜짐·꺼짐 판정은 순수 함수(또는 작은 store)로 두고 Vitest로 검증한다.

---

## 규칙 설명

App Router에는 이동 종료 이벤트가 없다. `onRouterTransitionStart`는 Next가 이동 transition 안에서 부르므로, 그 안에서 `useOptimistic` setter(true)를 부르면 이동이 끝날 때(새 화면 commit, 같은 주소, 연속 이동, `error.tsx` 표시, `loading.tsx` fallback 표시 포함) React가 값을 false로 되돌린다. Next의 `useLinkStatus`와 같은 방식이다. 이 동작은 16.4.6 소스에서 확인한 것이므로 Next를 올릴 때 확인 목록에 넣는다.

`loading.tsx`가 있는 화면은 fallback이 즉시 commit되어 진행 바가 곧 꺼지고 스켈레톤이 이어 받는다.

✅ 올바른 예 (요지)
```ts
// src/instrumentation-client.ts
import { markNavigationStart } from '@/shared/progress/navigationProgress';

export function onRouterTransitionStart() {
  markNavigationStart(); // 등록된 useOptimistic setter(true). 등록 전이면 아무것도 하지 않는다
}
```

```ts
// shared/progress/navigationProgress.ts
let setPending: ((value: boolean) => void) | null = null;
export const registerNavigationPending = (setter: typeof setPending) => { setPending = setter; };
export const markNavigationStart = () => setPending?.(true);
// refresh처럼 onRouterTransitionStart가 없는 이동에 쓴다
export const startNavigation = (navigate: () => void) =>
  startTransition(() => { markNavigationStart(); navigate(); });
```

```ts
// shared/progress/useGlobalProgress.ts: 루트 layout의 GlobalProgressBarView가 부르고 visible을 돌려준다
const [navigating, setNavigating] = useOptimistic(false);
useEffect(() => { registerNavigationPending(setNavigating); return () => registerNavigationPending(null); }, [setNavigating]);
const requestCount = useSyncExternalStore(subscribe, getCount, () => 0); // 서버 값 0: 하이드레이션 불일치 없음
const visible = useProgressVisibility(navigating || requestCount > 0); // 지연 200ms, 최소 500ms
```

```ts
// shared/api/client.ts: 기존 재발급 interceptor 아래에 추가(순서가 중요)
api.interceptors.request.use((config) => { increaseRequest(); return config; });
api.interceptors.response.use(
  (response) => { decreaseRequest(); return response; },
  (error) => { decreaseRequest(); return Promise.reject(error); },
);
```

❌ 금지 예
- 화면마다 자체 진행 바·스피너를 만든다(전역 진행 바와 이중 표시).
- 줄이는 interceptor를 재발급 interceptor보다 먼저 등록한다(401 응답에서 0이 됐다가 재시도에서 다시 켜짐).
- pathname·searchParams 변경만으로 이동 종료를 판정한다(같은 주소 이동과 `router.refresh()`에서 진행 바가 남음).
- `useRouter().refresh()`를 직접 부른다(진행 바가 나오지 않음).

## 테스트

- 필수 대상: 켜짐·꺼짐 판정(지연 안에 끝나면 표시 안 함, 최소 표시 시간, 꺼지는 중 다시 켜짐), 요청 수(동시 요청, 성공·실패·취소, 401 재발급 성공·실패 재시도 중 0이 되지 않음, 재발급 대상 아닌 `/api/auth/` 401), `useAppRouter`의 refresh가 `startNavigation`을 거치는지, `_background` 요청은 성공·실패·재시도 모두 요청 수를 바꾸지 않음.
- 기존 `client.test.ts`는 바꾸지 않는다.
- 이동 감지(instrumentation·`useOptimistic`)는 jsdom으로 확인할 수 없으므로 브라우저 확인 목록으로 확인한다: 네트워크 속도 제한 Slow 4G에서 메뉴 이동, 같은 메뉴 다시 클릭, 연속 클릭, 뒤로·앞으로, 캘린더 월 이동, 저장 뒤 refresh, 통계 `error.tsx` 표시, 로그인 뒤 `/calendar` 이동.

## 한계

- 첫 진입·새로고침·주소 직접 입력은 브라우저 기본 표시를 따른다.
- 외부 주소 이동은 대상이 아니다.
- 서버의 `serverGet` 조회는 요청 수에 잡히지 않고 이동 감지로 표시된다.
