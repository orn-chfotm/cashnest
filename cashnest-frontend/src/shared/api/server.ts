import 'server-only';
import { headers } from 'next/headers';
import { redirect } from 'next/navigation';
import { DEFAULT_MESSAGE } from './errors';
import { HttpStatus } from './httpStatus';
import type { FailResponse, SuccessResponse } from './types';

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
