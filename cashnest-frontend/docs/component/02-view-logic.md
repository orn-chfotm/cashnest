# view와 로직 분리

> `import`와 규칙에 무관한 코드는 생략했다(`// ...`).

관련 문서: [폼 검증](../form/01-validation.md) · [브라우저 요청](../data/02-client-request.md)

## 용어
| 용어 | 뜻 |
|---|---|
| view | 화면 모양을 담당하는 `*.view.tsx` |
| 커스텀 훅 | `use`로 시작하는 함수. React의 상태·이벤트 로직을 view 밖으로 옮긴 것 |

## 핵심 규칙
1. view는 필요한 값과 함수를 훅에서 가져와 사용한다.
2. 아래 기준에 해당할 때만 분리한다.
3. 상태를 쓰는 로직은 훅, 상태가 없는 계산은 일반 함수로 둔다.

| 상황 | 처리 |
|---|---|
| 폼 | 검증은 항상 `schema`, 제출 처리는 훅으로 분리 |
| 브라우저의 API 호출 | 항상 훅으로 분리 |
| 열기·닫기 같은 간단한 상태 | view에 둠 |
| 그 밖의 이벤트 처리 함수 | 약 10줄을 넘거나 조건 분기가 여러 개면 분리 |

---

## 규칙 1. view는 훅에서 가져와 쓴다

✅ 올바른 예
```ts
// features/transaction/hooks/useDeleteTransaction.ts
'use client';

export function useDeleteTransaction(transactionId: number) {
  const router = useRouter();
  const { run, isPending } = useRequest(); // data/02-client-request.md

  const onDelete = () => {
    if (!window.confirm('거래를 삭제할까요?')) {
      return;
    }
    run(async () => {
      await deleteTransaction(transactionId);
      router.refresh();
    });
  };

  return { onDelete, isPending };
}
```

```tsx
// features/transaction/components/DeleteTransactionButton.view.tsx
'use client';

export function DeleteTransactionButtonView({ transactionId }: { transactionId: number }) {
  const { onDelete, isPending } = useDeleteTransaction(transactionId);

  return (
    <Button variant="ghost" disabled={isPending} onClick={onDelete}>
      삭제
    </Button>
  );
}
```

❌ 금지 예
```tsx
// ❌ view에 API 호출과 처리 로직이 섞임
export function DeleteTransactionButtonView({ transactionId }: { transactionId: number }) {
  const router = useRouter();
  const onClick = async () => {
    try {
      await axios.delete(`/api/transactions/${transactionId}`);
      router.refresh();
    } catch (e) {
      alert('삭제 실패');
    }
  };
  // ...
}
```

## 규칙 2. 기준에 해당할 때만 분리한다

✅ 올바른 예 (간단한 상태는 view에 둔다)
```tsx
// features/transaction/components/TransactionMemo.view.tsx
'use client';

export function TransactionMemoView({ memo }: { memo: string }) {
  const [isOpen, setIsOpen] = useState(false);

  return (
    <div>
      <Button onClick={() => setIsOpen((open) => !open)}>메모 {isOpen ? '닫기' : '보기'}</Button>
      {isOpen && <p>{memo}</p>}
    </div>
  );
}
```

❌ 금지 예
```ts
// ❌ 한 줄짜리 상태를 위한 훅 파일: 파일만 늘어난다
export function useToggleMemo() {
  const [isOpen, setIsOpen] = useState(false);
  return { isOpen, toggle: () => setIsOpen((open) => !open) };
}
```

## 규칙 3. 훅과 일반 함수를 구분한다

React 상태나 다른 훅을 쓰지 않으면 훅으로 만들지 않는다. 일반 함수는 Server Component에서도 쓸 수 있다.

✅ 올바른 예
```ts
// features/transaction/lib/parseTransactionSearch.ts
export function parseTransactionSearch(
  params: Record<string, string | string[] | undefined>,
): TransactionSearch {
  const first = (value: string | string[] | undefined) =>
    Array.isArray(value) ? value[0] : value;
  const page = Number(first(params.page) ?? 0);

  return {
    from: first(params.from),
    to: first(params.to),
    type: first(params.type),
    keyword: first(params.keyword),
    page: Number.isInteger(page) && page >= 0 ? page : 0,
  };
}
```

❌ 금지 예
```ts
// ❌ 상태가 없는데 훅으로 만듦: Server Component에서 쓸 수 없는 것처럼 보인다
export function useParseTransactionSearch(params: URLSearchParams) {
  // ...
}
```
