# 쿠키 인증 (FE)

> `import`와 규칙에 무관한 코드는 생략했다(`// ...`). 쿠키 발급과 CSRF 설정은 [BE 쿠키 인증](../../../cashnest-backend/docs/security/01-cookie-auth.md), 전체 흐름은 [아키텍처](../../../docs/project/02-architecture.md)를 따른다.

## 용어
| 용어 | 뜻 |
|---|---|
| `HttpOnly` 쿠키 | 화면의 JavaScript가 읽거나 바꿀 수 없는 쿠키 |
| rewrites | 브라우저의 `/api` 요청을 Next.js가 Spring으로 전달하는 설정 |
| `proxy.ts` | 화면을 그리기 **전에** 실행되는 Next.js 코드 (이전 이름 `middleware`) |
| CSRF | 다른 사이트가 사용자의 쿠키를 이용해 몰래 요청하는 공격 |

| 쿠키 | JavaScript 읽기 | 용도 |
|---|---|---|
| `access_token`, `refresh_token` | 불가 (`HttpOnly`) | 로그인 |
| `XSRF-TOKEN` | 가능 | CSRF 확인용. 로그인 토큰이 아니다 |

Node 서버는 로그인 세션을 보관하지 않는다. 받은 쿠키를 Spring에 전달한다.

## 핵심 규칙
1. 로그인 토큰은 BE가 발급한 `HttpOnly` + `Secure` + `SameSite=Lax` 쿠키에만 둔다.
2. 브라우저의 BE 요청은 같은 주소의 rewrites를 거친다.
3. 화면 요청의 토큰 재발급은 `proxy.ts`에서 한다.
4. 브라우저 요청의 401 재발급은 한 번에 하나만 실행한다.
5. 변경 요청에는 CSRF 헤더를 보낸다.

## 첫 구현 때 확인할 것
아래는 공식 문서에서 확인하지 못했다. 동작을 확인하기 전에는 완료로 보지 않는다.
- `proxy.ts`에서 바꾼 요청 쿠키가 **같은 요청의** Server Component에 보이는지
- rewrites가 `Cookie`, `Set-Cookie`, CSRF 헤더를 그대로 전달하는지 (대상 주소가 빌드 결과에 기록되는 것과 GET 요청·BE 404 응답 본문 전달은 project-setup에서 확인했다)
- rewrites를 거친 SSE 스트리밍
- rewrites를 거친 10MB 파일 업로드: 크기 제한은 별도 시험 서버(`next start` 16.4.6)에서 확인했고 `proxyClientMaxBodySize: '12mb'`가 필요하다([파일 업로드와 상태 조회](../data/04-file-upload.md)). 이 앱에서의 확인과 파일 요청의 401 재시도는 남아 있다
- CSRF 쿠키의 최초 발급, 로그인·로그아웃 뒤 갱신
- `http://localhost`에서 `Secure` 쿠키 동작 (브라우저별)
- 소셜 로그인의 redirect URI가 FE 주소로 만들어지는지
- 연속 흐름: 로그인 → CSRF 쿠키 확인 → 재발급 → 서버 조회 → 로그아웃
- `access_token` 쿠키가 있는데 BE가 401을 반환하는 경우. 현재 예제의 서버 조회는 재발급 없이 `/login`으로 이동하므로 의도한 동작인지 확인한다
- 재발급 실패(화면 요청, 브라우저 요청)
- 화면 요청의 재발급 실패 때 proxy.ts가 `NextResponse.next()` 응답에 전달한 쿠키 삭제 `Set-Cookie`가, 이어서 서버 조회가 401을 받아 `/login`으로 이동할 때도 유지돼 브라우저의 `access_token`·`refresh_token` 쿠키가 지워지는지
- 여러 요청이 동시에 재발급하는 경우(여러 탭 포함)

아래에서 `⚠ 검증 전`이 붙은 규칙은 이 목록을 확인하기 전까지 [검증 상태 표기](../../../docs/README.md)를 따른다.

---

## 규칙 1. 토큰은 HttpOnly 쿠키에만

브라우저 JavaScript는 로그인 토큰을 읽거나 저장하지 않는다. Next.js 서버 코드(`proxy.ts`, 서버 조회)는 BE에 전달하고 재발급 결과를 반영하는 데 필요한 쿠키 처리만 한다. 토큰 값을 로그에 남기거나 Client Component의 props·응답 본문으로 넘기지 않는다. `HttpOnly`는 JavaScript의 접근을 막는다. 사용자가 개발자 도구에서 값을 바꾸는 것은 막지 못하며, 바뀐 토큰은 BE의 서명 검증이 거부한다. 악성 스크립트(XSS)는 토큰을 읽지 못해도 요청은 보낼 수 있으므로 XSS 방어가 별도로 필요하다.

✅ 올바른 예
```ts
// features/user/api/auth.api.ts
export async function login(values: LoginFormValues) {
  await api.post('/api/auth/login', values); // 204, 토큰은 Set-Cookie로 저장된다
}

export async function logout() {
  await api.post('/api/auth/logout'); // BE가 쿠키를 삭제한다
  window.location.assign('/login');   // 브라우저에 남은 화면 데이터를 비운다
}
```

❌ 금지 예
```ts
// ❌ 저장소에 토큰 보관: 화면의 모든 스크립트가 읽을 수 있다
localStorage.setItem('accessToken', token);
sessionStorage.setItem('refreshToken', token);
```

```ts
// ❌ JavaScript가 읽을 수 있는 쿠키, 전역 상태에 보관
document.cookie = `access_token=${token}`;
let accessToken = response.data.data.accessToken;
```

## 규칙 2. rewrites로 같은 주소를 사용한다

> ⚠ 검증 전: 헤더·쿠키 전달, 스트리밍·업로드, OAuth redirect URI

✅ 올바른 예
```ts
// next.config.ts
const BE = process.env.BE_INTERNAL_URL;

export default {
  experimental: { proxyClientMaxBodySize: '12mb' }, // BE max-request-size와 같게
  async rewrites() {
    return [
      { source: '/api/:path*', destination: `${BE}/api/:path*` },
      { source: '/oauth2/:path*', destination: `${BE}/oauth2/:path*` },
      { source: '/login/oauth2/:path*', destination: `${BE}/login/oauth2/:path*` },
    ];
  },
};
```

```tsx
// 소셜 로그인: 페이지 이동으로 시작한다. BE가 쿠키를 설정한 뒤 FE 화면으로 돌려보낸다
<a href="/oauth2/authorization/kakao">카카오로 로그인</a>
```

❌ 금지 예
```ts
// ❌ 브라우저에 BE 주소를 공개해 직접 호출
const BE = process.env.NEXT_PUBLIC_BE_URL;
```

## 규칙 3. 화면 요청의 재발급은 proxy.ts에서

> ⚠ 검증 전: 바꾼 쿠키의 같은 요청 반영, CSRF 확인 통과, 재발급 실패·동시 재발급, 재발급 실패 때 쿠키 삭제 전달과 `/login` 이동 뒤 유지

Server Component는 렌더링 중에 쿠키를 설정할 수 없다. 그래서 화면을 그리기 전에 재발급한다. 새 쿠키는 **두 곳**에 반영해야 한다.
- 이번 화면을 그리는 서버: 요청 헤더
- 브라우저: 응답의 `Set-Cookie`

`access_token` 쿠키는 토큰보다 먼저 만료되도록 BE가 발급하므로, 쿠키가 없으면 재발급 대상이다.

✅ 올바른 예
```ts
// src/proxy.ts
export async function proxy(request: NextRequest) {
  const needsRefresh =
    !request.cookies.has('access_token') && request.cookies.has('refresh_token');
  if (!needsRefresh) {
    return NextResponse.next();
  }

  const refreshed = await fetch(`${process.env.BE_INTERNAL_URL}/api/auth/refresh`, {
    method: 'POST',
    headers: {
      cookie: request.headers.get('cookie') ?? '',
      'X-XSRF-TOKEN': request.cookies.get('XSRF-TOKEN')?.value ?? '',
    },
    cache: 'no-store',
  });
  if (!refreshed.ok) {
    // BE가 보낸 쿠키 삭제 Set-Cookie를 브라우저에 전달한다
    const response = NextResponse.next();
    refreshed.headers.getSetCookie().forEach((line) => response.headers.append('set-cookie', line));
    return response; // 서버 조회가 401을 받아 로그인 화면으로 보낸다
  }

  const setCookies = refreshed.headers.getSetCookie();

  // 1) 이번 렌더링용: 요청 쿠키를 새 값으로 바꾼다
  setCookies.forEach((line) => {
    const pair = line.split(';')[0];
    const separator = pair.indexOf('=');
    request.cookies.set(pair.slice(0, separator), pair.slice(separator + 1));
  });
  const response = NextResponse.next({ request: { headers: new Headers(request.headers) } });

  // 2) 브라우저용: BE의 Set-Cookie를 속성까지 그대로 전달한다
  setCookies.forEach((line) => response.headers.append('set-cookie', line));
  return response;
}

export const config = {
  matcher: ['/((?!api|oauth2|login/oauth2|_next/static|_next/image|favicon.ico).*)'],
};
```

Refresh Token은 교체하지 않는다([아키텍처 §4.0](../../../docs/project/02-architecture.md)). 동시에 재발급해도 각 요청이 새 Access Token을 받을 뿐 세션은 무효가 되지 않는다. 교체를 도입하려면 동시 처리부터 설계한다.

❌ 금지 예
```ts
// ❌ Server Component 렌더링 중 쿠키 설정: 지원되지 않는다
export default async function Page() {
  (await cookies()).set('access_token', token);
}
```

```ts
// ❌ 응답에만 반영: 이번 화면은 만료된 상태로 조회한다
const response = NextResponse.next();
response.headers.append('set-cookie', line);
```

```ts
// ❌ 재발급 실패 때 BE의 Set-Cookie를 버림: 무효한 refresh_token 쿠키가 남아 화면 요청마다 실패할 재발급을 다시 호출한다
if (!refreshed.ok) {
  return NextResponse.next();
}
```

## 규칙 4. 브라우저 401은 한 번만 재발급한다

> ⚠ 검증 전: 재발급 실패·동시 재발급, 재발급 요청의 CSRF 확인

동시에 실패한 요청들은 같은 재발급 결과를 기다린다. 실패하면 오류를 그대로 넘기고, 화면 이동은 [공통 오류 처리](../error/01-handling.md)가 한다. 로그인 실패도 401이므로 `/api/auth/` 요청은 제외한다.

✅ 올바른 예
```ts
// shared/api/client.ts  (api 인스턴스 생성은 data/02-client-request.md)
const refreshClient = axios.create({
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
}); // 인터셉터가 없는 인스턴스

let refreshing: Promise<boolean> | null = null;

function refreshOnce() {
  refreshing ??= refreshClient
    .post('/api/auth/refresh')
    .then(() => true, () => false)
    .finally(() => {
      refreshing = null;
    });
  return refreshing;
}

api.interceptors.response.use(undefined, async (error) => {
  const config = error.config;
  const canRetry =
    error.response?.status === HttpStatus.UNAUTHORIZED && // shared/api/httpStatus.ts
    !config?.url?.startsWith('/api/auth/') &&
    !config?._retried;

  if (canRetry && (await refreshOnce())) {
    config._retried = true; // _retried는 Axios 설정 타입에 확장해 선언한다
    return api(config);
  }
  return Promise.reject(error);
});
```

❌ 금지 예
```ts
// ❌ 요청마다 재발급 호출, 재시도 제한 없음: 재발급이 몰리거나 무한 반복된다
if (error.response.status === HttpStatus.UNAUTHORIZED) {
  await api.post('/api/auth/refresh');
  return api(error.config);
}
```

## 규칙 5. 변경 요청에는 CSRF 헤더

> ⚠ 검증 전: CSRF 쿠키의 최초 발급과 로그인·로그아웃 뒤 갱신

POST·PUT·PATCH·DELETE는 `XSRF-TOKEN` 쿠키 값을 `X-XSRF-TOKEN` 헤더로 보낸다. 로그인 요청도 포함한다. Axios 인스턴스 설정으로 처리하므로 호출 함수에는 작성하지 않는다. CSRF 확인에 실패하면 403이다.

✅ 올바른 예
```ts
export const api = axios.create({
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
});
```

❌ 금지 예
```ts
// ❌ 인스턴스를 거치지 않은 변경 요청: CSRF 헤더가 없어 403이 된다
await fetch('/api/ledgers', { method: 'POST', body: JSON.stringify(values) });
```
