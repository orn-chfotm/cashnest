# 디렉터리 구조

> 예시의 도메인·화면은 설명용이다. `import`와 규칙에 무관한 코드는 생략했다(`// ...`).

관련 문서: [이름 규칙](02-naming.md) · [서버·클라이언트 컴포넌트](../component/01-server-client.md)

## 용어
| 용어 | 뜻 |
|---|---|
| App Router | `src/app/`의 폴더 구조가 URL이 되는 Next.js 방식 |
| route group `(이름)` | 디스크에는 있는 폴더지만 **URL에서는 빠지는** 폴더 |
| private folder `_이름` | URL이 되지 않는 폴더 |

## 핵심 규칙
1. `app/`은 주소와 조립만, 도메인 코드는 `features/<domain>/`, 공통 코드는 `shared/`에 둔다.
2. 의존 방향은 `app → features → shared`다.
3. 도메인끼리는 직접 import하지 않고 `app/`에서 조립한다.
4. URL을 바꾸지 않고 화면을 묶을 때 `()`를 쓴다.
5. `page.tsx`는 조립만 한다.

---

## 규칙 1. 세 영역으로 나눈다

✅ 올바른 예
```
cashnest-frontend/src/
├─ app/                              # 주소
│  ├─ (auth)/login/page.tsx          # /login
│  ├─ (main)/layout.tsx              # 메뉴가 있는 공통 레이아웃
│  ├─ (main)/transactions/
│  │  ├─ page.tsx                    # /transactions
│  │  ├─ loading.tsx
│  │  ├─ error.tsx
│  │  └─ [id]/
│  │     ├─ page.tsx                 # /transactions/1
│  │     └─ not-found.tsx
│  └─ layout.tsx
├─ features/                         # 도메인 (BE 패키지 이름과 맞춘다)
│  └─ transaction/
│     ├─ api/                        # BE 호출 함수
│     ├─ components/                 # view
│     ├─ hooks/                      # 상태·이벤트 로직
│     ├─ schemas/                    # 입력 검증
│     ├─ lib/                        # 상태가 없는 함수
│     └─ types/
├─ shared/                           # 여러 도메인이 함께 쓰는 것
│  ├─ api/                           # API 클라이언트, 응답 타입, HTTP 상태 상수, 오류 처리
│  ├─ hooks/                         # useRequest 등 공통 훅
│  ├─ lib/
│  └─ ui/                            # shadcn/ui 컴포넌트
└─ proxy.ts                          # 화면 요청 전처리 (app/과 같은 위치)
```

도메인 안의 하위 폴더는 필요한 것만 만든다.

❌ 금지 예
```
// ❌ 도메인 코드가 app에 섞임: 다른 화면에서 재사용할 위치가 애매해진다
src/app/transactions/
├─ page.tsx
├─ TransactionList.tsx
└─ transactionApi.ts
```

## 규칙 2. 의존은 한 방향이다

✅ 올바른 예
```ts
// features/transaction/components/TransactionList.view.tsx
import { Button } from '@/shared/ui/button';
```

❌ 금지 예
```ts
// ❌ shared가 도메인을 안다: 공통 코드가 특정 도메인에 묶인다
// shared/lib/format.ts
import type { TransactionType } from '@/features/transaction/types/transaction.types';
```

## 규칙 3. 도메인끼리는 app에서 조립한다

거래 폼에 카테고리 목록이 필요하면 `page.tsx`가 가져와 props로 넘긴다. 거래 쪽은 필요한 모양만 자기 타입으로 선언한다.

✅ 올바른 예
```tsx
// app/(main)/transactions/new/page.tsx
export default async function NewTransactionPage() {
  const result = await getCategories(); // features/category
  if (!result.ok) {
    return <p>{result.error.message}</p>;
  }
  return <TransactionFormView categories={result.data} />; // features/transaction
}
```

```ts
// features/transaction/types/transaction.types.ts
export interface CategoryOption {
  id: number;
  name: string;
  type: TransactionType;
}
```

❌ 금지 예
```tsx
// ❌ 거래 도메인이 카테고리 도메인을 직접 import
// features/transaction/components/TransactionForm.view.tsx
import { getCategories } from '@/features/category/api/category.server.api';
```

## 규칙 4. `()`는 URL을 바꾸지 않고 묶는다

`(auth)` 폴더는 **실제로 존재**한다. URL에만 나타나지 않는다. 서로 다른 레이아웃을 적용하거나 관련 화면을 묶을 때 쓴다. 두 그룹에 같은 URL이 되는 화면을 만들지 않는다.

✅ 올바른 예
```
app/(auth)/login/page.tsx        →  /login          메뉴 없는 레이아웃
app/(main)/transactions/page.tsx →  /transactions   메뉴 있는 레이아웃
```

❌ 금지 예
```
// ❌ 두 파일 모두 /settings가 되어 충돌한다
app/(auth)/settings/page.tsx
app/(main)/settings/page.tsx
```

## 규칙 5. page.tsx는 조립만 한다

`page.tsx`는 URL 값(`params`, `searchParams`)을 읽어 도메인 컴포넌트에 넘긴다. 최신 Next.js에서 두 값은 `Promise`이므로 `await`한다.

✅ 올바른 예
```tsx
// app/(main)/transactions/page.tsx
export default async function TransactionsPage({
  searchParams,
}: {
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}) {
  const condition = parseTransactionSearch(await searchParams);

  return (
    <>
      <TransactionFilterView condition={condition} />
      <TransactionListView condition={condition} />
    </>
  );
}
```

❌ 금지 예
```tsx
// ❌ page에 조회, 화면, 이벤트를 모두 작성
'use client';

export default function TransactionsPage() {
  const [items, setItems] = useState([]);
  useEffect(() => {
    fetch('/api/transactions').then(/* ... */);
  }, []);
  return <table>{/* ... */}</table>;
}
```
