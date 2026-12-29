# 브라우저 요청 (Axios + React)

> `import`와 규칙에 무관한 코드는 생략했다(`// ...`). 타입(`SuccessResponse` 등)은 [서버 데이터 조회](01-server-fetch.md)를 따른다.
> 상태 관리 라이브러리는 쓰지 않는다. 추가가 필요하면 [라이브러리 도입 절차](../01-stack-and-structure.md)를 따른다.

관련 문서: [오류 처리](../error/01-handling.md) · [쿠키 인증](../auth/01-cookie-auth.md)

## 용어
| 용어 | 뜻 |
|---|---|
| `useState` | 화면에 반영되는 값을 보관하는 React 기본 기능. 값을 바꾸면 화면을 다시 그린다 |
| `useRef` | 값을 보관하지만 바꿔도 화면을 다시 그리지 않는 React 기본 기능 |
| 커스텀 훅 | `use`로 시작하는 함수. 상태·이벤트 로직을 view 밖에 모은다 |

## 핵심 규칙
1. 브라우저 요청은 `shared/api/client.ts`의 Axios 인스턴스와 상대 경로 `/api`를 쓴다.
2. 호출 함수는 `xxx.api.ts`에 두고, view에서 직접 호출하지 않는다.
3. 이벤트로 시작하는 요청은 공통 훅 `useRequest`로 실행한다.
4. 브라우저 조회는 필요한 화면에만 쓴다.

---

## 규칙 1. Axios 인스턴스와 상대 경로

같은 주소로 요청하므로 쿠키는 브라우저가 자동으로 보낸다. 토큰을 헤더에 직접 넣지 않는다. 재발급 인터셉터는 [쿠키 인증](../auth/01-cookie-auth.md)에 있다. `api` 요청은 [전역 진행 바](03-global-progress.md)에 자동으로 표시된다. 새 Axios 인스턴스를 만들지 않는다(재발급용 `refreshClient` 제외).

✅ 올바른 예
```ts
// shared/api/client.ts
import axios from 'axios';

export const api = axios.create({
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
});
```

❌ 금지 예
```ts
// ❌ Spring 주소를 직접 호출: 다른 origin이 되어 쿠키·CSRF 설계가 깨진다
axios.create({ baseURL: 'http://localhost:8080' });
```

```ts
// ❌ 토큰을 읽어 헤더에 넣음
config.headers.Authorization = `Bearer ${localStorage.getItem('accessToken')}`;
```

## 규칙 2. 호출 함수는 api 파일에

호출 함수는 요청을 보내고 `data`를 반환한다. alert나 화면 이동은 하지 않는다.

✅ 올바른 예
```ts
// features/ledger/api/ledger.api.ts
export async function createLedger(request: LedgerCreateRequest) {
  const response = await api.post<SuccessResponse<Ledger>>('/api/ledgers', request);
  return response.data.data;
}

export async function deleteLedger(id: number) {
  await api.delete(`/api/ledgers/${id}`); // 204
}
```

❌ 금지 예
```ts
// ❌ 호출 함수가 오류를 삼키고 alert: 호출한 쪽이 실패를 알 수 없다
export async function deleteLedger(id: number) {
  try {
    await api.delete(`/api/ledgers/${id}`);
  } catch (e) {
    alert('실패');
  }
}
```

## 규칙 3. 요청은 useRequest로 실행한다

`useRequest`는 세 가지를 맡는다.
- 요청 중 상태(`isPending`)
- 중복 실행 방지. `isPending`은 화면이 다시 그려진 뒤에 반영되므로, 연속 클릭은 `useRef` 값으로 막는다
- 실패 시 [공통 오류 처리](../error/01-handling.md)

✅ 올바른 예
```ts
// shared/hooks/useRequest.ts
'use client';

export function useRequest() {
  const [isPending, setIsPending] = useState(false);
  const running = useRef(false);

  const run = async (
    task: () => Promise<void>,
    onError: (error: unknown) => void = handleRequestError,
  ) => {
    if (running.current) {
      return;
    }
    running.current = true;
    setIsPending(true);
    try {
      await task();
    } catch (error) {
      onError(error);
    } finally {
      running.current = false;
      setIsPending(false);
    }
  };

  return { run, isPending };
}
```

```ts
// 사용하는 훅
const router = useAppRouter(); // refresh에 진행 바 표시: 03-global-progress.md
const { run, isPending } = useRequest();

const onDelete = () =>
  run(async () => {
    await deleteLedger(ledgerId);
    router.refresh(); // 서버에서 목록을 다시 그린다
  });
```

❌ 금지 예
```ts
// ❌ 요청마다 상태와 오류 처리를 직접 작성: 중복 클릭 방지나 alert를 빠뜨리기 쉽다
const [loading, setLoading] = useState(false);

const onDelete = async () => {
  setLoading(true);
  await deleteLedger(ledgerId); // 실패하면 loading이 true로 남는다
  setLoading(false);
};
```

## 규칙 4. 브라우저 조회는 필요한 화면에만

| 상황 | 방식 |
|---|---|
| 첫 화면 목록·상세, 필터, 페이지 이동 | [서버 조회](01-server-fetch.md) |
| 무한 스크롤, 입력 중 자동 완성처럼 화면을 유지한 채 가져오는 경우 | 커스텀 훅 + Axios |
| 뒤에서 처리되는 작업의 상태(업로드) | 커스텀 훅 + Axios, 5초 간격 ([파일 업로드와 상태 조회](04-file-upload.md)) |

- 첫 묶음이 첫 화면에 필요하면 서버에서 조회해 초깃값으로 넘긴다.
- `useState`의 초깃값은 처음 한 번만 쓰인다. 필터가 바뀌면 상태를 새로 시작하도록 `key`를 지정한다.
- 이 방식의 목록은 `router.refresh()`로 갱신되지 않는다. 변경 후에는 훅의 상태를 직접 갱신한다.
- 입력할 때마다 조회하는 자동 완성은 늦게 도착한 이전 응답이 최신 결과를 덮을 수 있다. 요청 취소(`AbortController`)가 필요하며, `useRequest`의 중복 방지는 이 용도에 쓰지 않는다.

✅ 올바른 예 (무한 스크롤)
```ts
// features/ledger/hooks/useLedgerScroll.ts
'use client';

export function useLedgerScroll(
  condition: LedgerSearch,
  firstPage: PageResult<LedgerSummary>,
) {
  const [items, setItems] = useState(firstPage.items);
  const [page, setPage] = useState(firstPage.page);
  const [totalPages, setTotalPages] = useState(firstPage.totalPages);
  const { run, isPending } = useRequest();
  const hasNext = page + 1 < totalPages;

  const loadMore = () =>
    run(async () => {
      const next = await fetchLedgerPage({ ...condition, page: page + 1 });
      setItems((current) => [...current, ...next.items]);
      setPage(next.page);
      setTotalPages(next.totalPages);
    });

  return { items, hasNext, loadMore, isPending };
}
```

```tsx
// Server Component에서 조건이 바뀌면 상태를 새로 시작한다
<LedgerScrollView key={toQueryString(condition)} condition={condition} firstPage={result.data} />
```

❌ 금지 예
```tsx
// ❌ view의 useEffect에서 첫 화면 데이터를 조회
useEffect(() => {
  api.get('/api/ledgers').then((response) => setItems(response.data.data.items));
}, []);
```
