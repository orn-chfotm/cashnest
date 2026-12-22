import { NextResponse, type NextRequest } from 'next/server';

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
    // BE가 보낸 쿠키 삭제용 Set-Cookie를 브라우저로 전달한다
    const response = NextResponse.next();
    refreshed.headers.getSetCookie().forEach((line) => response.headers.append('set-cookie', line));
    return response;
  }

  const setCookies = refreshed.headers.getSetCookie();

  // 1) 이번 render용: 요청 쿠키를 새 값으로 바꾼다
  setCookies.forEach((line) => {
    const pair = line.split(';')[0];
    const separator = pair.indexOf('=');
    request.cookies.set(pair.slice(0, separator), pair.slice(separator + 1));
  });
  const response = NextResponse.next({ request: { headers: new Headers(request.headers) } });

  // 2) 브라우저용: Set-Cookie를 속성까지 그대로 전달한다
  setCookies.forEach((line) => response.headers.append('set-cookie', line));
  return response;
}

export const config = {
  matcher: ['/((?!api|oauth2|login/oauth2|_next/static|_next/image|favicon.ico).*)'],
};
