import { api } from '@/shared/api/client';

const CSRF_COOKIE = 'XSRF-TOKEN';

export async function ensureCsrfCookie(): Promise<void> {
  const exists = document.cookie.split('; ').some((pair) => pair.startsWith(`${CSRF_COOKIE}=`));
  if (!exists) {
    await api.get('/api/auth/csrf');
  }
}
