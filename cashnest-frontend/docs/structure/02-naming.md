# 이름 규칙

관련 문서: [디렉터리 구조](01-directory.md) · [view와 로직 분리](../component/02-view-logic.md)

## 핵심 규칙
1. 폴더는 kebab-case다.
2. 파일 이름의 접미사로 역할을 드러낸다.
3. 프레임워크와 도구가 정한 파일 이름은 그대로 둔다.
4. 컴포넌트·타입은 PascalCase, 함수·변수는 camelCase다.

---

## 규칙 1. 폴더는 kebab-case

✅ 올바른 예
```
features/saving-goal/
app/(main)/ai-report/page.tsx
```

❌ 금지 예
```
// ❌ 대문자·밑줄 혼용 (_로 시작하면 Next.js의 private folder가 된다)
features/SavingGoal/
features/saving_goal/
```

## 규칙 2. 접미사로 역할을 드러낸다

| 역할 | 형식 | 예 |
|---|---|---|
| view | `PascalCase.view.tsx` | `TransactionList.view.tsx` |
| 훅 | `useXxx.ts` | `useTransactionForm.ts` |
| 입력 검증 | `xxx.schema.ts` | `transactionForm.schema.ts` |
| 브라우저 API 호출 | `xxx.api.ts` | `transaction.api.ts` |
| 서버 API 호출 | `xxx.server.api.ts` | `transaction.server.api.ts` |
| 타입 | `xxx.types.ts` | `transaction.types.ts` |
| 상태 없는 함수 | `camelCase.ts` (`lib/`) | `parseTransactionSearch.ts` |

✅ 올바른 예
```
features/transaction/
├─ api/transaction.api.ts
├─ api/transaction.server.api.ts
├─ components/TransactionForm.view.tsx
├─ hooks/useTransactionForm.ts
├─ schemas/transactionForm.schema.ts
├─ lib/parseTransactionSearch.ts
└─ types/transaction.types.ts
```

❌ 금지 예
```
// ❌ 이름만으로 역할을 알 수 없다
features/transaction/components/form.tsx
features/transaction/hooks/transaction.ts
features/transaction/utils.ts
```

## 규칙 3. 정해진 파일 이름은 그대로 둔다

Next.js 예약 파일(`page.tsx`, `layout.tsx`, `loading.tsx`, `error.tsx`, `not-found.tsx`, `proxy.ts`)과 shadcn/ui가 생성한 파일(`button.tsx` 등)은 접미사를 붙이지 않는다.

✅ 올바른 예
```
app/(main)/transactions/page.tsx
shared/ui/button.tsx
```

❌ 금지 예
```
// ❌ Next.js가 화면으로 인식하지 못한다
app/(main)/transactions/Transactions.view.tsx
```

## 규칙 4. 코드 안의 이름

view 컴포넌트는 `XxxView`, 이벤트 처리 함수는 `onXxx` 또는 `handleXxx`로 짓는다. BE와 주고받는 필드 이름은 BE의 이름을 그대로 쓴다.

✅ 올바른 예
```ts
export function TransactionListView() {}
export function useTransactionForm() {}
export interface TransactionSummary {
  id: number;
  categoryName: string;
  amount: number;
  transactionDate: string;
}
```

❌ 금지 예
```ts
// ❌ BE 필드 이름을 임의로 바꿈
export interface transaction_summary {
  category: string;
  price: number;
}
```
