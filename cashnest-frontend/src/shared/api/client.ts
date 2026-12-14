import axios from 'axios';
import { HttpStatus } from './httpStatus';

declare module 'axios' {
  interface AxiosRequestConfig {
    _retried?: boolean;
  }
}

export const api = axios.create({
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
});

// the instance without interceptors used for token refresh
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
