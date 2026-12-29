# 오류 처리

> `import`와 규칙에 무관한 코드는 생략했다(`// ...`). 응답 형식과 `code`는 [BE 응답 문서](../../../cashnest-backend/docs/api/01-response.md)를 따른다.

관련 문서: [서버 데이터 조회](../data/01-server-fetch.md) · [폼 검증](../form/01-validation.md) · [쿠키 인증](../auth/01-cookie-auth.md)

## 핵심 규칙
1. 성공 여부는 HTTP 상태 코드로 판단한다. 2xx가 성공이며, 상태 비교에는 `HttpStatus` 상수를 쓴다. 실패 이유는 본문의 `message`, `details`, `code`로 받는다.
2. 브라우저 요청의 alert는 공통 함수(`handleRequestError`) 한곳에서 띄운다.
3. 화면에서 직접 처리할 요청은 `useRequest`에 오류 처리 함수를 넘긴다.
4. 서버 조회 오류는 alert이 아니라 화면으로 처리한다.

| 상황 | 처리 위치 |
|---|---|
| 브라우저 요청 실패 | 공통 처리: `message` alert |
| 브라우저 401 (재발급 실패) | 공통 처리: 로그인 화면으로 이동 |
| 400 + `details`, 폼 | [입력창 아래](../form/01-validation.md) |
| 서버 조회 401 | `redirect('/login')` |
| 서버 조회 404 (상세 화면) | `notFound()` → `not-found.tsx` |
| 서버 조회 그 밖의 4xx | `message`를 화면에 렌더링 |
| 서버 조회 5xx, 예상 못 한 오류 | `error.tsx` |
| 파일 접수 실패 | 파일 선택 자리에 `message` ([파일 업로드와 상태 조회](../data/04-file-upload.md)) |
| 주기적 조회 실패 | 알리지 않고 다음 차례에 다시. 401만 공통 처리 |

---

## 규칙 1. 상태 코드로 판단한다

상태 코드는 HTTP 응답의 상태 코드(status line)로 받는다. 본문에는 `status` 필드가 없다. 성공 여부는 직접 비교하지 않고 Axios의 기본 동작(2xx가 아니면 예외)과 `fetch`의 `response.ok`로 판단한다. 특정 상태를 따로 처리할 때만 `HttpStatus`와 비교한다.

✅ 올바른 예
```ts
// shared/api/httpStatus.ts
export const HttpStatus = {
  OK: 200,
  CREATED: 201,
  NO_CONTENT: 204,
  BAD_REQUEST: 400,
  UNAUTHORIZED: 401,
  FORBIDDEN: 403,
  NOT_FOUND: 404,
  METHOD_NOT_ALLOWED: 405,
  CONFLICT: 409,
  PAYLOAD_TOO_LARGE: 413,
  TOO_MANY_REQUESTS: 429,
  INTERNAL_SERVER_ERROR: 500,
  SERVICE_UNAVAILABLE: 503,
} as const;
```

```ts
// shared/api/errors.ts
import { isAxiosError, type AxiosError } from 'axios';
import { HttpStatus } from './httpStatus';

export const DEFAULT_MESSAGE = '일시적인 오류가 발생했습니다. 잠시 후 다시 시도해주세요.';

// 화면에 다른 문구가 필요한 code만 등록한다
const MESSAGE_OVERRIDES: Record<string, string> = {};

export function messageOf(error: unknown): string {
  if (!isAxiosError<FailResponse>(error)) {
    return DEFAULT_MESSAGE;
  }
  const body = error.response?.data; // 네트워크 오류면 response가 없다
  return (body?.code && MESSAGE_OVERRIDES[body.code]) || body?.message || DEFAULT_MESSAGE;
}

export function isFieldError(error: unknown): error is AxiosError<FailResponse> & {
  response: { data: FailResponse };
} {
  return (
    isAxiosError<FailResponse>(error) &&
    error.response?.status === HttpStatus.BAD_REQUEST &&
    (error.response.data?.details?.length ?? 0) > 0
  );
}
```

❌ 금지 예
```ts
// ❌ 본문의 success 값으로 판단: 응답에 success 필드는 없다
if (!response.data.success) {
  notify(response.data.message);
}
```

```ts
// ❌ 숫자를 직접 비교: 의미가 드러나지 않고 상태 값이 파일마다 흩어진다
if (error.response?.status === 404) {
  router.push('/ledgers');
}
```

```ts
// ❌ 200만 성공으로 판단: 201(생성)과 204(본문 없음)가 실패가 된다
if (response.status === HttpStatus.OK) {
  router.refresh();
}
```

```ts
// ❌ message 문구로 분기: 문구를 고치면 깨진다. code로 분기한다
if (messageOf(error) === '거래를 찾을 수 없습니다.') {
  router.push('/ledgers');
}
```

## 규칙 2. alert는 한곳에서

[`useRequest`](../data/02-client-request.md)는 요청이 실패하면 기본으로 `handleRequestError`를 호출한다. 그래서 각 훅에는 alert 코드를 쓰지 않는다. alert 방식을 바꿀 때 한 파일만 고치도록 `notify`를 거친다. 아래 파일은 브라우저에서만 호출한다.

✅ 올바른 예
```ts
// shared/lib/notify.ts
export function notify(message: string) {
  window.alert(message);
}
```

```ts
// shared/api/handleRequestError.ts
export function handleRequestError(error: unknown) {
  if (isAxiosError(error)) {
    const isAuthRequest = error.config?.url?.startsWith('/api/auth/');
    if (error.response?.status === HttpStatus.UNAUTHORIZED && !isAuthRequest) {
      window.location.assign('/login'); // 재발급까지 실패한 경우
      return;
    }
  } else {
    console.error(error); // 요청 오류가 아닌 코드 오류의 원인을 남긴다
  }
  notify(messageOf(error));
}
```

Axios 오류 객체는 로그에 남기지 않는다. 요청 설정과 header, 로그인 요청의 본문이 들어 있을 수 있다.

```ts
// 훅: 오류 코드를 따로 쓰지 않아도 실패하면 alert된다
run(async () => {
  await deleteLedger(ledgerId);
  router.refresh();
});
```

❌ 금지 예
```ts
// ❌ 훅마다 alert: 문구와 401 처리가 화면마다 달라진다
run(
  () => deleteLedger(ledgerId),
  (error) => alert(messageOf(error)),
);
```

```ts
// ❌ Axios 인터셉터에서 alert: 화면에서 직접 처리하려는 요청도 alert가 뜬다
api.interceptors.response.use(undefined, (error) => {
  alert(error.response.data.message);
  return Promise.reject(error);
});
```

## 규칙 3. 직접 처리할 요청은 오류 처리 함수를 넘긴다

`useRequest`의 `run`에 두 번째 인자를 넘기면 공통 alert 대신 그 함수가 실행된다. 직접 처리하지 않는 오류(401 등)는 `handleRequestError`에 다시 넘긴다. 폼은 [`handleFormError`](../form/01-validation.md)를 쓴다.

✅ 올바른 예
```ts
run(
  async () => {
    await checkCategoryName(name);
    setNameMessage('사용할 수 있는 이름입니다.');
  },
  (error) => {
    if (isAxiosError(error) && error.response?.status === HttpStatus.CONFLICT) {
      setNameMessage(messageOf(error)); // 화면에 표시
      return;
    }
    handleRequestError(error);
  },
);
```

❌ 금지 예
```ts
// ❌ 빈 함수로 알림만 끔: 사용자가 실패를 알 수 없다
run(() => deleteLedger(ledgerId), () => {});
```

## 규칙 4. 서버 조회 오류는 화면으로

서버에는 `alert`가 없다. 예상할 수 있는 4xx는 `message`를 값으로 받아 화면에 렌더링한다. 던진 오류의 message는 운영 환경에서 브라우저에 그대로 전달되지 않으므로, BE 문구를 `throw`로 전달하지 않는다.

✅ 올바른 예
```tsx
// app/(main)/ledgers/[id]/page.tsx
export default async function LedgerDetailPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  const result = await getLedger(Number(id));

  if (!result.ok && result.status === HttpStatus.NOT_FOUND) {
    notFound(); // try/catch로 감싸지 않는다
  }
  if (!result.ok) {
    return <p role="alert">{result.error.message}</p>;
  }
  return <LedgerDetailView ledger={result.data} />;
}
```

```tsx
// app/(main)/ledgers/[id]/not-found.tsx
export default function NotFound() {
  return <p>거래를 찾을 수 없습니다.</p>;
}
```

`error.tsx`는 Client Component다. 다시 시도 함수의 이름은 Next.js 버전에 따라 다르다. 공식 문서 기준 16.3부터 `retry`이며, 설치한 버전을 확인한다.

```tsx
// app/(main)/ledgers/error.tsx
'use client';

export default function ErrorPage({ retry }: { error: unknown; retry: () => void }) {
  return (
    <div role="alert">
      <p>화면을 불러오지 못했습니다.</p>
      <button onClick={() => retry()}>다시 시도</button>
    </div>
  );
}
```

❌ 금지 예
```ts
// ❌ BE message를 throw로 전달: 운영 환경에서는 error.tsx에 일반 문구만 전달된다
throw new Error(result.error.message);
```
