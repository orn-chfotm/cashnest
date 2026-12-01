import { isAxiosError } from 'axios';
import { notify } from '@/shared/lib/notify';
import { messageOf } from './errors';
import { HttpStatus } from './httpStatus';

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
