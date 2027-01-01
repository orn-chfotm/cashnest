import { isAxiosError } from 'axios';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { HttpStatus } from '@/shared/api/httpStatus';
import type { FailResponse } from '@/shared/api/types';

/** BE 오류 `code`. 응답이 없거나 BE의 응답이 아니면 undefined다. */
export function errorCodeOf(error: unknown): string | undefined {
  return isAxiosError<FailResponse>(error) ? error.response?.data?.code : undefined;
}

/** 사용자가 시작하지 않은 조회의 실패. 401(재발급 실패)만 공통 처리에 넘기고 나머지는 알리지 않는다. */
export function handleSilentError(error: unknown): void {
  if (!isAxiosError(error)) {
    console.error(error);
    return;
  }
  if (error.response?.status === HttpStatus.UNAUTHORIZED) {
    handleRequestError(error);
  }
}
