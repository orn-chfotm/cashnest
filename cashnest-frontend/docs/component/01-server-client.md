# 서버 컴포넌트와 클라이언트 컴포넌트

> `import`와 규칙에 무관한 코드는 생략했다(`// ...`).

관련 문서: [서버 데이터 조회](../data/01-server-fetch.md) · [view와 로직 분리](02-view-logic.md)

## 용어
| 용어 | 뜻 |
|---|---|
| Server Component | 기본값. Node 서버에서만 실행하고 **결과 화면만** 브라우저에 보낸다 |
| Client Component | 파일 첫 줄에 `'use client'`. 첫 HTML은 서버에서도 만들지만, JavaScript를 브라우저에 보내 이벤트·상태가 동작한다 |
| 하이드레이션 | 서버가 보낸 HTML에 브라우저의 JavaScript를 연결하는 과정 |

| 필요한 것 | 선택 |
|---|---|
| 데이터 조회 후 목록·상세 표시, 링크 | Server |
| `onClick`·`onSubmit` 등 이벤트, `useState`·`useEffect`, 브라우저 API | Client |

## 핵심 규칙
1. 기본은 Server Component다. 첫 화면 데이터는 Server Component에서 그린다.
2. `'use client'`는 상호작용이 필요한 가장 작은 컴포넌트에 붙인다.
3. 서버에서 클라이언트로는 직렬화할 수 있는 값만 넘긴다.
4. 서버 전용 코드에는 `import 'server-only'`를 선언한다.
5. 차트(Recharts)는 Client Component다.
6. 서버와 브라우저에서 같은 결과가 나오게 표시한다.

---

## 규칙 1. 기본은 Server Component

✅ 올바른 예
```tsx
// features/ledger/components/LedgerList.view.tsx  ('use client' 없음)
export async function LedgerListView({ condition }: { condition: LedgerSearch }) {
  const result = await searchLedgers(condition);
  if (!result.ok) {
    return <p role="alert">{result.error.message}</p>;
  }
  if (result.data.items.length === 0) {
    return <p>조건에 맞는 거래가 없습니다.</p>;
  }

  return (
    <ul>
      {result.data.items.map((item) => (
        <li key={item.id}>
          {item.ledgerDate} {item.categoryName} {formatWon(item.amount)}
          <DeleteLedgerButtonView ledgerId={item.id} />
        </li>
      ))}
    </ul>
  );
}
```

❌ 금지 예
```tsx
// ❌ 첫 화면 데이터를 브라우저에서 조회: 빈 화면이 먼저 보이고 목록 코드가 브라우저로 전송된다
'use client';

export function LedgerListView() {
  const [items, setItems] = useState<LedgerSummary[]>([]);
  useEffect(() => {
    fetchLedgers().then(setItems);
  }, []);
  // ...
}
```

무한 스크롤처럼 브라우저 조회가 필요한 경우는 [브라우저 요청](../data/02-client-request.md)을 따른다.

## 규칙 2. 'use client'는 말단에

✅ 올바른 예
```tsx
// features/ledger/components/DeleteLedgerButton.view.tsx
'use client';

export function DeleteLedgerButtonView({ ledgerId }: { ledgerId: number }) {
  const { onDelete, isPending } = useDeleteLedger(ledgerId);

  return (
    <Button variant="ghost" disabled={isPending} onClick={onDelete}>
      삭제
    </Button>
  );
}
```

❌ 금지 예
```tsx
// ❌ 버튼 하나 때문에 목록 전체를 Client Component로 만듦
'use client';

export function LedgerListView({ items }: { items: LedgerSummary[] }) {
  // ...
}
```

`'use client'` 파일이 import하는 모듈도 브라우저 코드가 된다. Client Component 안에 Server Component를 보여야 하면 `children`으로 넘긴다.

## 규칙 3. 직렬화할 수 있는 값만 넘긴다

✅ 올바른 예
```tsx
<DeleteLedgerButtonView ledgerId={item.id} />
```

❌ 금지 예
```tsx
// ❌ Server Component에서 일반 함수를 넘길 수 없다
<DeleteLedgerButtonView onDelete={() => remove(item.id)} />
```

필요한 값만 넘긴다. 서버에서 받은 객체 전체나 비밀값을 넘기면 브라우저에 노출된다.

## 규칙 4. 서버 전용 코드를 분리한다

✅ 올바른 예
```ts
// features/ledger/api/ledger.server.api.ts
import 'server-only'; // 브라우저 코드에서 import하면 빌드가 실패한다
```

❌ 금지 예
```ts
// ❌ 서버 전용 값을 브라우저 코드에서 사용
'use client';
const url = process.env.BE_INTERNAL_URL;
```

## 규칙 5. 차트는 Client Component

데이터는 Server Component에서 조회하고, 차트 컴포넌트에 props로 넘긴다.

서버 HTML에는 차트 SVG가 없고 크기 스타일을 가진 바깥 `div`만 나온다. SVG는 하이드레이션 뒤 브라우저에서 그린다(Recharts 3.11.3 확인). 그래서 차트 자리의 높이(또는 `aspect-ratio`)를 정해 둔다. 폭을 영역에 맞출 때는 차트의 `responsive` prop에 `style`로 폭·높이를 주거나, 높이를 정한 부모 안에 `ResponsiveContainer`를 둔다.

✅ 올바른 예
```tsx
// features/statistics/components/CategoryChart.view.tsx
'use client';

export function CategoryChartView({ items }: { items: CategorySpending[] }) {
  return <PieChart width={320} height={320}>{/* ... */}</PieChart>;
}
```

```tsx
// features/statistics/components/CategorySection.view.tsx  (Server)
const result = await getCategorySpending(month);
// ...
return <CategoryChartView items={result.data} />;
```

❌ 금지 예
```tsx
// ❌ Server Component에서 Recharts를 직접 사용
export async function CategorySectionView() {
  return <PieChart>{/* ... */}</PieChart>;
}
```

✅ 올바른 예
```tsx
// 폭은 영역에 맞추고 높이는 비율로 정한다
<PieChart responsive style={{ width: '100%', maxWidth: 320, aspectRatio: 1 }}>{/* ... */}</PieChart>
```

❌ 금지 예
```tsx
// ❌ 높이가 없는 부모: 높이 0이라 차트가 그려지지 않고 경고도 없다
<div>
  <ResponsiveContainer width="100%" height="100%">{/* ... */}</ResponsiveContainer>
</div>
```

## 규칙 6. 서버와 브라우저의 표시를 일치시킨다

서버와 브라우저의 시간대·시각이 다르면 하이드레이션 오류가 난다. 시각에는 `Asia/Seoul`을 지정한다. `ledgerDate`(`2026-11-30`)는 날짜 문자열이므로 `Date`로 바꾸지 않고 사용한다.

✅ 올바른 예
```ts
// shared/lib/format.ts
const won = new Intl.NumberFormat('ko-KR');
const dateTime = new Intl.DateTimeFormat('ko-KR', {
  timeZone: 'Asia/Seoul',
  dateStyle: 'medium',
  timeStyle: 'short',
});

export const formatWon = (amount: number) => `${won.format(amount)}원`;
export const formatDateTime = (iso: string) => dateTime.format(new Date(iso));
```

❌ 금지 예
```tsx
// ❌ 렌더링할 때마다, 실행 위치마다 결과가 다르다
<span>{new Date().toLocaleString()}</span>
```
