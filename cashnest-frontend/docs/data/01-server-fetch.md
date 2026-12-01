# 서버 데이터 조회 (첫 화면)

> `import`와 규칙에 무관한 코드는 생략했다(`// ...`). 응답 형식은 [BE 응답 문서](../../../cashnest-backend/docs/api/01-response.md)를 따른다.

관련 문서: [서버·클라이언트 컴포넌트](../component/01-server-client.md) · [오류 처리](../error/01-handling.md) · [쿠키 인증](../auth/01-cookie-auth.md)

## 핵심 규칙
1. 첫 화면에 그릴 데이터는 Node 서버에서 조회해 Server Component로 그린다.
2. 서버 요청은 `shared/api/server.ts` 한곳을 거친다. 도구는 `fetch`다.
3. 사용자 데이터는 캐시하지 않는다(`no-store`).
4. 필터·페이지는 URL에 담는다.
5. 변경 후에는 `router.refresh()`로 서버에서 다시 그린다.

```
브라우저 → /transactions?type=EXPENSE (쿠키 포함)
         → Node: Server Component가 쿠키를 Spring에 전달해 조회
         → 완성된 목록을 브라우저에 전달
```

---

## 규칙 1. 첫 화면 데이터는 서버에서 조회한다

✅ 올바른 예
```ts
// features/transaction/api/transaction.server.api.ts
import 'server-only';

export function searchTransactions(condition: TransactionSearch) {
  const query = toQueryString(condition); // 값이 있는 항목만 URL 파라미터로
  return serverGet<PageResult<TransactionSummary>>(`/api/transactions?${query}`);
}

export function getTransaction(id: number) {
  return serverGet<Transaction>(`/api/transactions/${id}`);
}
```

```ts
// features/transaction/lib/toQueryString.ts
export function toQueryString(condition: TransactionSearch): string {
  const query = new URLSearchParams();
  Object.entries(condition).forEach(([key, value]) => {
    if (value !== undefined && value !== '') {
      query.set(key, String(value));
    }
  });
  return query.toString();
}
```

❌ 금지 예
```ts
// ❌ Server Component에서 자기 Next.js의 /api를 다시 호출: Spring을 직접 호출한다
await fetch('http://localhost:3000/api/transactions');
```

## 규칙 2. 서버 요청은 한곳을 거친다

쿠키 전달, 캐시 설정, 401 처리를 한곳에 둔다. 쿠키는 요청 헤더에서 읽는다. [`proxy.ts`](../auth/01-cookie-auth.md)가 재발급한 값이 요청 헤더로 전달되기 때문이다.

✅ 올바른 예
```ts
// shared/api/types.ts
export interface SuccessResponse<T> {
  data: T;
}

export interface FailResponse {
  code: string;
  message: string;
  details: { field: string; reason: string }[];
}

export interface PageResult<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
```

```ts
// shared/api/server.ts
import 'server-only';
import { headers } from 'next/headers';
import { redirect } from 'next/navigation';
import { DEFAULT_MESSAGE } from './errors'; // error/01-handling.md
import { HttpStatus } from './httpStatus';

// UNKNOWN_ERROR는 BE가 보내지 않는 FE 전용 code다
const UNKNOWN_FAIL: FailResponse = { code: 'UNKNOWN_ERROR', message: DEFAULT_MESSAGE, details: [] };

export type ServerResult<T> =
  | { ok: true; data: T }
  | { ok: false; status: number; error: FailResponse };

export async function serverGet<T>(path: string): Promise<ServerResult<T>> {
  const response = await fetch(`${process.env.BE_INTERNAL_URL}${path}`, {
    headers: { cookie: (await headers()).get('cookie') ?? '' },
    cache: 'no-store',
  });

  if (response.status === HttpStatus.UNAUTHORIZED) {
    redirect('/login'); // redirect는 try/catch로 감싸지 않는다
  }
  if (response.status >= HttpStatus.INTERNAL_SERVER_ERROR) {
    throw new Error(`BE request failed: ${response.status}`); // error.tsx
  }
  if (!response.ok) {
    // 본문이 JSON이 아니어도 상태 코드는 유지한다
    const error: FailResponse = await response.json().catch(() => UNKNOWN_FAIL);
    return { ok: false, status: response.status, error };
  }

  const body = (await response.json()) as SuccessResponse<T>;
  return { ok: true, data: body.data };
}
```

❌ 금지 예
```ts
// ❌ 컴포넌트마다 직접 fetch: 쿠키 전달이나 캐시 설정을 빠뜨리기 쉽다
const response = await fetch(`${process.env.BE_INTERNAL_URL}/api/transactions`);
```

## 규칙 3. 사용자 데이터는 캐시하지 않는다

캐시된 응답이 다른 사용자에게 보일 수 있다.

✅ 올바른 예
```ts
await fetch(url, { headers: { cookie }, cache: 'no-store' });
```

❌ 금지 예
```ts
// ❌ 쿠키가 포함된 사용자 응답을 캐시
await fetch(url, { headers: { cookie }, cache: 'force-cache' });
```

```ts
// ❌ 모듈 변수에 사용자 데이터를 보관: 서버의 모든 요청이 공유한다
let cachedTransactions: Transaction[] | null = null;
```

## 규칙 4. 필터·페이지는 URL에 담는다

URL이 바뀌면 서버가 목록을 다시 그린다. 새로고침이나 링크 공유에도 조건이 유지된다. 필터는 HTML `form`의 GET 제출로 만들면 `'use client'`가 필요 없다.

✅ 올바른 예
```tsx
// features/transaction/components/TransactionFilter.view.tsx  (Server)
export function TransactionFilterView({ condition }: { condition: TransactionSearch }) {
  return (
    <form action="/transactions" method="get">
      <input type="date" name="from" defaultValue={condition.from} />
      <input type="date" name="to" defaultValue={condition.to} />
      <input name="keyword" maxLength={50} defaultValue={condition.keyword} />
      <button type="submit">검색</button>
    </form>
  );
}
```

```tsx
// 페이지 이동은 링크로
<Link href={`/transactions?${toQueryString({ ...condition, page: condition.page + 1 })}`}>다음</Link>
```

조회 중 화면은 `loading.tsx`에 둔다.

```tsx
// app/(main)/transactions/loading.tsx
export default function Loading() {
  return <p>불러오는 중입니다.</p>;
}
```

❌ 금지 예
```tsx
// ❌ 필터를 컴포넌트 상태에만 보관: 서버가 조건을 알 수 없다
const [type, setType] = useState('EXPENSE');
```

## 규칙 5. 변경 후에는 router.refresh()

`router.refresh()`는 서버에서 화면을 다시 받아 합친다. 영향을 받지 않는 `useState` 값은 유지된다. 이 문서의 조회는 `no-store`이므로 새 데이터를 가져온다.

✅ 올바른 예
```ts
// useRequest: data/02-client-request.md
run(async () => {
  await createTransaction(request);
  router.refresh();
});
```

❌ 금지 예
```ts
// ❌ 전체 새로고침: 화면 상태가 모두 사라진다
await createTransaction(request);
window.location.reload();
```

```ts
// ❌ 서버가 그린 목록과 별개로 브라우저 목록을 따로 관리: 두 값이 어긋난다
const created = await createTransaction(request);
setItems((items) => [created, ...items]);
```
