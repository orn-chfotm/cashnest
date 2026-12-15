# 폼과 입력 검증

> `import`와 규칙에 무관한 코드는 생략했다(`// ...`). 제한 값과 문구는 [BE 입력 검증](../../../cashnest-backend/docs/dto/03-validation.md) 예시와 맞춘 설명용 값이다.
> 폼·검증 라이브러리는 쓰지 않는다. React의 `useState`와 검증 함수로 작성한다.

관련 문서: [view와 로직 분리](../component/02-view-logic.md) · [브라우저 요청](../data/02-client-request.md) · [오류 처리](../error/01-handling.md)

## 용어
| 용어 | 뜻 |
|---|---|
| 제어 컴포넌트 | 입력창의 값을 React 상태로 관리하는 방식. `value`와 `onChange`를 함께 지정한다 |

## 핵심 규칙
1. 폼은 검증(schema 파일), 훅(상태·제출), view(화면)로 나눈다.
2. 입력 상태는 문자열로 보관하고, 제출할 때 BE 요청 타입으로 바꾼다.
3. FE 규칙과 문구는 BE 검증과 맞춘다. **FE 검증이 있어도 BE 검증은 필요하다.**
4. 입력 오류는 입력창 아래에 표시한다.
5. BE의 `details`도 해당 입력창 아래에 표시하고, 대응하는 입력창이 없으면 alert한다.

---

## 규칙 1. 검증, 훅, view로 나눈다

✅ 올바른 예
```ts
// features/transaction/hooks/useTransactionForm.ts
'use client';

const INITIAL: TransactionFormInput = {
  categoryId: '',
  type: 'EXPENSE',
  amount: '',
  transactionDate: '',
  memo: '',
};
const FIELDS = ['categoryId', 'type', 'amount', 'transactionDate', 'memo'] as const;

export function useTransactionForm() {
  const router = useRouter();
  const [values, setValues] = useState(INITIAL);
  const [errors, setErrors] = useState<FormErrors<TransactionFormInput>>({});
  const { run, isPending } = useRequest();

  const onChange = (event: ChangeEvent<HTMLInputElement | HTMLSelectElement>) => {
    const { name, value } = event.target;
    setValues((current) => ({ ...current, [name]: value }));
    setErrors((current) => ({ ...current, [name]: undefined }));
  };

  const onSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault(); // 브라우저의 기본 제출(화면 새로고침)을 막는다

    const found = validateTransactionForm(values);
    setErrors(found);
    if (Object.keys(found).length > 0) {
      return;
    }

    run(
      async () => {
        await createTransaction(toTransactionRequest(values));
        setValues(INITIAL);
        router.refresh();
      },
      (error) => handleFormError(error, FIELDS, setErrors), // 규칙 5
    );
  };

  return { values, errors, onChange, onSubmit, isPending };
}
```

```tsx
// features/transaction/components/TransactionForm.view.tsx
'use client';

export function TransactionFormView({ categories }: { categories: CategoryOption[] }) {
  const { values, errors, onChange, onSubmit, isPending } = useTransactionForm();

  return (
    <form onSubmit={onSubmit} noValidate>
      <select name="type" value={values.type} onChange={onChange}>
        <option value="EXPENSE">지출</option>
        <option value="INCOME">수입</option>
      </select>
      <FieldErrorView message={errors.type} />

      <select name="categoryId" value={values.categoryId} onChange={onChange}>
        <option value="">카테고리 선택</option>
        {categories.filter((category) => category.type === values.type).map((category) => (
          <option key={category.id} value={category.id}>{category.name}</option>
        ))}
      </select>
      <FieldErrorView message={errors.categoryId} />

      <Input name="amount" type="number" inputMode="numeric" value={values.amount} onChange={onChange} />
      <FieldErrorView message={errors.amount} />

      <Input name="transactionDate" type="date" value={values.transactionDate} onChange={onChange} />
      <FieldErrorView message={errors.transactionDate} />

      <Input name="memo" value={values.memo} onChange={onChange} />
      <FieldErrorView message={errors.memo} />

      <TransactionSubmitButtonView isPending={isPending} />
    </form>
  );
}
```

입력창의 `name`은 상태의 필드 이름, BE 요청의 필드 이름과 같게 한다.

❌ 금지 예
```tsx
// ❌ view의 제출 함수에서 직접 검증
const onSubmit = () => {
  if (!amount) alert('금액을 입력해주세요.');
  else if (Number(amount) <= 0) alert('금액 오류');
  // ...
};
```

```tsx
// ❌ 입력창마다 useState를 따로 선언: 필드가 늘수록 초기화·검증·제출 코드가 흩어진다
const [amount, setAmount] = useState('');
const [memo, setMemo] = useState('');
const [categoryId, setCategoryId] = useState('');
```

## 규칙 2. 입력은 문자열, 제출할 때 변환한다

입력창의 값은 항상 문자열이다. 빈 값을 숫자로 바꾸면 `0`이 되므로, 입력 상태는 문자열로 보관한다. 검증 함수와 변환 함수는 상태를 쓰지 않는 일반 함수다.

✅ 올바른 예
```ts
// shared/lib/formErrors.ts
export type FormErrors<T> = Partial<Record<keyof T, string>>;
```

```ts
// features/transaction/schemas/transactionForm.schema.ts
export interface TransactionFormInput {
  categoryId: string;
  type: TransactionType;
  amount: string;
  transactionDate: string;
  memo: string;
}

export interface TransactionCreateRequest {
  categoryId: number;
  type: TransactionType;
  amount: number;
  transactionDate: string;
  memo: string;
}

export function validateTransactionForm(values: TransactionFormInput) {
  const errors: FormErrors<TransactionFormInput> = {};

  if (!values.categoryId) {
    errors.categoryId = '카테고리를 선택해주세요.';
  }

  const amount = Number(values.amount);
  if (values.amount.trim() === '') {
    errors.amount = '금액을 입력해주세요.';
  } else if (!Number.isSafeInteger(amount)) {
    errors.amount = '금액은 원 단위 정수로 입력해주세요.';
  } else if (amount <= 0) {
    errors.amount = '금액은 0원보다 커야 합니다.';
  }

  if (!values.transactionDate) {
    errors.transactionDate = '거래일을 입력해주세요.';
  }
  if (values.memo.length > 200) {
    errors.memo = '메모는 200자 이하로 입력해주세요.';
  }

  return errors; // 오류가 없는 필드는 넣지 않는다
}

export function toTransactionRequest(values: TransactionFormInput): TransactionCreateRequest {
  return {
    ...values,
    categoryId: Number(values.categoryId),
    amount: Number(values.amount),
  };
}
```

❌ 금지 예
```ts
// ❌ 입력할 때 숫자로 변환: 칸을 비우면 0이 되고, "입력하지 않음"과 구별할 수 없다
setValues({ ...values, amount: Number(event.target.value) });
```

## 규칙 3. BE 검증과 맞춘다

| BE 제약 | FE 검사 |
|---|---|
| `@NotNull` | 빈 문자열이 아닌지 |
| `@NotBlank` | `value.trim() !== ''` |
| `@Positive` / `@PositiveOrZero` | `> 0` / `>= 0` |
| `@Size(min, max)` | `value.length` 범위 |

BE 제한 값이나 문구를 바꾸면 같은 작업에서 검증 함수도 바꾼다. DB 조회가 필요한 검증(중복 등)은 FE에 만들지 않고 BE 응답을 표시한다.

✅ 올바른 예
```ts
if (values.memo.length > 200) { // BE: @Size(max = 200)
  errors.memo = '메모는 200자 이하로 입력해주세요.';
}
```

❌ 금지 예
```ts
// ❌ BE와 다른 제한: FE를 통과한 값이 BE에서 거부된다
if (values.memo.length > 500) {
  // ...
}
```

## 규칙 4. 입력창 아래에 표시한다

✅ 올바른 예
```tsx
// shared/ui/FieldError.view.tsx
export function FieldErrorView({ message }: { message?: string }) {
  return message ? <p role="alert" className="text-sm text-red-600">{message}</p> : null;
}
```

❌ 금지 예
```ts
// ❌ 입력 오류를 모두 alert: 어느 입력이 틀렸는지 알기 어렵다
alert(Object.values(found).join('\n'));
```

## 규칙 5. BE의 details를 입력창에 연결한다

BE는 검증에 실패하면 400과 `details: [{ field, reason }]`을 보낸다. 그 밖의 오류는 [공통 처리](../error/01-handling.md)에 넘긴다.

✅ 올바른 예
```ts
// shared/api/handleFormError.ts
export function handleFormError<T>(
  error: unknown,
  fields: readonly (keyof T & string)[],
  setErrors: (errors: FormErrors<T>) => void,
) {
  if (!isFieldError(error)) {
    handleRequestError(error);
    return;
  }

  const errors: FormErrors<T> = {};
  const unmatched: string[] = [];
  error.response.data.details.forEach(({ field, reason }) => {
    const target = fields.find((name) => name === field);
    if (target) {
      errors[target] = reason;
    } else {
      unmatched.push(reason); // 예: dateRangeValid
    }
  });

  setErrors(errors);
  if (unmatched.length > 0) {
    notify(unmatched.join('\n'));
  }
}
```

`isFieldError`, `handleRequestError`, `notify`는 [오류 처리](../error/01-handling.md)에 있다.

❌ 금지 예
```ts
// ❌ details를 버리고 대표 문구만 표시
(error) => notify('입력값을 확인해주세요.');
```
