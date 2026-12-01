import { isAxiosError, type AxiosError } from 'axios';
import { HttpStatus } from './httpStatus';
import type { FailResponse } from './types';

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
