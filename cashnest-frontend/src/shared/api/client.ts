import axios from 'axios';
import { decreaseRequest, increaseRequest } from '@/shared/progress/requestCount';
import { HttpStatus } from './httpStatus';

declare module 'axios' {
  interface AxiosRequestConfig {
    _retried?: boolean;
    /** 사용자가 시작하지 않은 주기적 조회. 전역 진행 바의 요청 수에 넣지 않는다. */
    _background?: boolean;
  }
}

export const api = axios.create({
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
});

// 토큰 재발급에 쓰는, interceptor가 없는 인스턴스
export const refreshClient = axios.create({
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
});

let refreshing: Promise<boolean> | null = null;

function refreshOnce() {
  refreshing ??= refreshClient
    .post('/api/auth/refresh')
    .then(
      () => true,
      () => false,
    )
    .finally(() => {
      refreshing = null;
    });
  return refreshing;
}

api.interceptors.response.use(undefined, async (error) => {
  const config = error.config;
  const canRetry =
    error.response?.status === HttpStatus.UNAUTHORIZED &&
    !config?.url?.startsWith('/api/auth/') &&
    !config?._retried;

  if (canRetry && (await refreshOnce())) {
    config._retried = true;
    return api(config);
  }
  return Promise.reject(error);
});

// 진행 중인 요청 수 집계. 재발급 interceptor보다 뒤에 등록해야 401 재시도 중 0이 되지 않는다.
// `_background` 요청은 늘리기와 줄이기를 모두 건너뛴다. 재발급 뒤 재시도에도 설정이 남는다.
api.interceptors.request.use((config) => {
  if (!config._background) {
    increaseRequest();
  }
  return config;
});
api.interceptors.response.use(
  (response) => {
    if (!response.config._background) {
      decreaseRequest();
    }
    return response;
  },
  (error) => {
    if (!error.config?._background) {
      decreaseRequest();
    }
    return Promise.reject(error);
  },
);
