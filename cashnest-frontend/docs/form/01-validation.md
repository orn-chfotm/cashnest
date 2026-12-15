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
2. 입력 상태는 문자열로 보관하고, 제출할 때 BE 요청 타입으로 바꾼다. BE에 보내지 않는 FE 전용 입력란은 이때 뺀다.
3. FE 규칙과 문구는 BE 검증과 맞춘다. **FE 검증이 있어도 BE 검증은 필요하다.**
4. 입력 오류는 입력창 아래에 표시한다.
5. BE의 `details`도 해당 입력창 아래에 표시하고, 대응하는 입력창이 없으면 alert한다.

---

## 규칙 1. 검증, 훅, view로 나눈다

✅ 올바른 예
```ts
// features/transaction/hooks/useTransactionForm.ts
'use client';

const FIELDS = ['categoryId', 'type', 'amount', 'transactionDate', 'memo', 'tags'] as const;

// 그 유형의 첫 카테고리(목록은 BE 정렬 순서). 0개면 빈 값: 제출 시 '카테고리를 선택해주세요.'
const firstOf = (categories: CategoryOption[], type: TransactionType) =>
  categories.find((category) => category.type === type) ?? null;

export function useTransactionForm(categories: CategoryOption[]) {
  const router = useRouter();
  const initial = (): TransactionFormInput => ({
    categoryId: String(firstOf(categories, 'EXPENSE')?.id ?? ''),
    type: 'EXPENSE',
    amount: '',
    transactionDate: '',
    memo: '',
    tags: [],
  });
  const [values, setValues] = useState(initial);
  const [selectedCategory, setSelectedCategory] = useState(() => firstOf(categories, 'EXPENSE')); // 표시용. 요청에는 categoryId만
  const [isPickerOpen, setPickerOpen] = useState(false);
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
        setValues(initial());
        setSelectedCategory(firstOf(categories, 'EXPENSE'));
        router.refresh();
      },
      (error) => handleFormError(error, FIELDS, setErrors), // 규칙 5
    );
  };

  const onSelectType = (type: TransactionType) => {
    const first = firstOf(categories, type); // 탭을 바꾸면 그 유형의 첫 카테고리를 자동 선택한다
    setValues((current) => ({ ...current, type, categoryId: String(first?.id ?? '') }));
    setSelectedCategory(first);
  };

  const onSelectCategory = (category: CategoryOption) => { // 선택 화면에서 고르거나 등록한 카테고리
    setValues((current) => ({ ...current, categoryId: String(category.id) }));
    setErrors((current) => ({ ...current, categoryId: undefined }));
    setSelectedCategory(category);
    setPickerOpen(false);
  };

  return {
    values, errors, onChange, onSubmit, isPending, selectedCategory, isPickerOpen,
    openPicker: () => setPickerOpen(true), closePicker: () => setPickerOpen(false),
    onSelectType, onSelectCategory,
    onAddTag: (tag: string) => setValues((current) => ({ ...current, tags: [...current.tags, tag] })),
    onRemoveTag: (tag: string) => setValues((current) => ({ ...current, tags: current.tags.filter((item) => item !== tag) })),
  };
}
```

```tsx
// features/transaction/components/TransactionForm.view.tsx
'use client';

export function TransactionFormView({ categories }: { categories: CategoryOption[] }) {
  const form = useTransactionForm(categories);
  const { values, errors, onChange, onSubmit, isPending } = form;

  if (form.isPickerOpen) {
    // 카테고리 선택 화면: 같은 경로에서 폼 대신 전체 화면으로 보인다. 입력 상태는 이 컴포넌트의 훅에 남는다
    return (
      <CategoryPickerView
        type={values.type}
        selectedId={values.categoryId}
        onSelect={form.onSelectCategory}
        onClose={form.closePicker}
      />
    );
  }

  return (
    <form onSubmit={onSubmit} noValidate>
      <div role="tablist">
        <button type="button" role="tab" aria-selected={values.type === 'EXPENSE'} onClick={() => form.onSelectType('EXPENSE')}>지출</button>
        <button type="button" role="tab" aria-selected={values.type === 'INCOME'} onClick={() => form.onSelectType('INCOME')}>수입</button>
      </div>

      <button type="button" onClick={form.openPicker}>
        {form.selectedCategory ? (
          <>
            <CategoryIconView color={form.selectedCategory.color} icon={form.selectedCategory.icon} />
            {form.selectedCategory.name}
          </>
        ) : '카테고리를 등록해주세요'}
      </button>
      <FieldErrorView message={errors.categoryId} />

      <Input name="amount" type="number" inputMode="numeric" value={values.amount} onChange={onChange} />
      <FieldErrorView message={errors.amount} />

      <Input name="transactionDate" type="date" value={values.transactionDate} onChange={onChange} />
      <FieldErrorView message={errors.transactionDate} />

      <Input name="memo" value={values.memo} onChange={onChange} />
      <FieldErrorView message={errors.memo} />

      <TagInputView tags={values.tags} onAdd={form.onAddTag} onRemove={form.onRemoveTag} />
      <FieldErrorView message={errors.tags} />

      <TransactionSubmitButtonView isPending={isPending} />
    </form>
  );
}
```

입력창의 `name`은 상태의 필드 이름, BE 요청의 필드 이름과 같게 한다. 예외로 BE에 보내지 않는 FE 전용 입력란(예: 가입 폼의 비밀번호 확인 `passwordConfirm`)은 상태의 필드 이름만 따르고, 요청 변환 함수(규칙 2)에서 빼며, 규칙 5의 `FIELDS`에도 넣지 않는다. 카테고리 선택 화면은 다른 경로로 이동하지 않고 같은 경로에서 폼 대신 보인다. 경로를 바꾸면 폼 컴포넌트가 사라져 입력 중인 값이 없어진다. 선택 화면을 연 채 브라우저 뒤로 가기를 누르면 거래 입력 페이지를 떠난다. 선택 화면의 위치와 import 예외는 [디렉터리 구조 규칙 3](../structure/01-directory.md)을 따른다.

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

입력창의 값은 항상 문자열이다. 여러 값을 받는 입력(태그)은 확정된 값의 문자열 배열로 둔다(아래 목록 입력). 빈 값을 숫자로 바꾸면 `0`이 되므로, 입력 상태는 문자열로 보관한다. 검증 함수와 변환 함수는 상태를 쓰지 않는 일반 함수다.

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
  tags: string[]; // 태그 이름. 상태에서도 확정된 값의 배열로 둔다
}

export interface TransactionCreateRequest {
  categoryId: number;
  type: TransactionType;
  amount: number;
  transactionDate: string;
  memo: string;
  tags: string[]; // 태그 이름. 상태에서도 확정된 값의 배열로 둔다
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

### 목록 입력(태그)

입력 중인 글자는 입력 컴포넌트(`TagInputView`, 훅 `useTagInput`)가 자기 상태로 들고 있고, 폼에는 확정된 이름만 배열로 넣는다. 입력이 바뀔 때마다 규칙을 바로 검사하고, 기존 태그는 `GET /api/tags?keyword=`(300ms 디바운스, useRequest)로 조회한다. 한글 조합 중(compositionstart~compositionend)에는 규칙 오류를 표시하지 않는다. '"입력값" 새로 만들기' 버튼은 규칙을 통과하고 조회 결과에 같은 이름(대소문자 무시)이 없을 때만 보인다. 같은 이름이 있으면 그 태그를 '#점심 12건, 마지막 사용 12월 14일 12:30'으로 보여 주고 그것을 고르게 한다. 새 태그는 거래를 저장할 때 BE가 만든다(API 계약 §4). BE가 원소 오류를 `tags[0]`처럼 보내면 FIELDS의 `tags`와 맞지 않아 alert로 표시된다(규칙 5). FE가 같은 규칙으로 막으므로 정상 입력에서는 생기지 않는다.

✅ 올바른 예
```ts
// features/transaction/schemas/tag.schema.ts
export const TAG_MAX_COUNT = 10;               // BE: tags @Size(max = 10)
export const TAG_MAX_LENGTH = 20;              // BE: 원소 @Size(max = 20)
export const TAG_PATTERN = /^[가-힣A-Za-z0-9]+$/; // BE: 원소 @Pattern

export const normalizeTag = (input: string) => input.normalize('NFC').trim();
export const isSameTag = (a: string, b: string) => normalizeTag(a).toLowerCase() === normalizeTag(b).toLowerCase();

export function validateTag(input: string, tags: string[]) {
  const tag = normalizeTag(input);
  if (tag === '') return '태그를 입력해주세요.';
  if (tag.length > TAG_MAX_LENGTH) return `태그는 ${TAG_MAX_LENGTH}자 이하로 입력해주세요.`;
  if (!TAG_PATTERN.test(tag)) return '태그는 한글, 영문, 숫자만 입력할 수 있습니다.';
  if (tags.some((item) => isSameTag(item, tag))) return '이미 추가한 태그입니다.';
  if (tags.length >= TAG_MAX_COUNT) return `태그는 ${TAG_MAX_COUNT}개까지 입력할 수 있습니다.`;
  return undefined;
}

// 새로 만들기 버튼: 규칙 통과 + 내 기존 태그에 같은 이름 없음
export const canCreateTag = (input: string, tags: string[], suggestions: TagSuggestion[]) =>
  validateTag(input, tags) === undefined && !suggestions.some((item) => isSameTag(item.name, input));
```

❌ 금지 예
```ts
// ❌ 쉼표로 이어 붙인 문자열 하나로 보관: 개수·중복 검사를 매번 다시 나눠야 한다
const [tags, setTags] = useState('점심,회사');
```

```tsx
// ❌ 기존 태그 조회 없이 새로 만들기를 보임: 'Lunch'가 있는데 'lunch'를 새로 만드는 것처럼 보인다
{validateTag(input, tags) === undefined && <button>"{input}" 새로 만들기</button>}
```

### FE 전용 입력란

요청 변환 함수는 요청 필드만 골라 새 객체를 만든다. 상태를 펼쳐(`...values`) 만들거나 상태를 그대로 보내면 FE 전용 값이 요청 본문에 실린다. 모든 상태 필드가 요청 필드일 때만 위 `toTransactionRequest`처럼 펼칠 수 있다.

✅ 올바른 예
```ts
// features/user/schemas/signupForm.schema.ts
export interface SignupFormInput {
  email: string;
  password: string;
  passwordConfirm: string; // FE 전용. 요청에 보내지 않는다
}

export function toSignupRequest(values: SignupFormInput): SignupRequest {
  return { email: values.email, password: values.password };
}
```

❌ 금지 예
```ts
// ❌ 상태를 그대로 보냄: passwordConfirm이 요청 본문에 실린다
await signup(values);
```

### 두 입력을 비교하는 검증

비밀번호 확인처럼 다른 칸과 비교하는 검증은 비교 대상 칸의 검증과 따로 수행하고, 결과를 자기 칸의 오류로 넣는다. 비교 대상 칸이 틀려도 건너뛰지 않으므로 제출 한 번에 고칠 칸이 모두 표시된다. 값은 앞뒤 공백 제거나 대소문자 변환 없이 그대로 비교한다. BE에 대응 제약이 없으므로 문구는 [아키텍처 4.1절](../../../docs/project/02-architecture.md)을 따른다.

✅ 올바른 예
```ts
export function validateSignupPasswordConfirm(password: string, passwordConfirm: string) {
  if (passwordConfirm === '') {
    return '비밀번호 확인을 입력해주세요.';
  }
  if (passwordConfirm !== password) {
    return '비밀번호가 일치하지 않습니다.';
  }
  return undefined;
}

// validateSignupForm 안
const passwordConfirm = validateSignupPasswordConfirm(values.password, values.passwordConfirm);
if (passwordConfirm) {
  errors.passwordConfirm = passwordConfirm; // password 오류 여부와 관계없이 확인한다
}
```

❌ 금지 예
```ts
// ❌ 비밀번호 칸이 통과해야만 확인 칸을 검사: 두 칸이 모두 틀려도 한 칸만 표시돼 다시 제출해야 한다
if (!errors.password && values.passwordConfirm !== values.password) {
  // ...
}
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
