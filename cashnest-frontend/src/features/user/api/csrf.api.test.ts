import { beforeEach, describe, expect, it, vi } from 'vitest';
import { api } from '@/shared/api/client';
import { ensureCsrfCookie } from './csrf.api';

vi.mock('@/shared/api/client', () => ({ api: { get: vi.fn(async () => ({})) } }));

function clearCookie() {
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
}

describe('ensureCsrfCookie', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    clearCookie();
  });

  it('calls GET /api/auth/csrf when the XSRF-TOKEN cookie is missing', async () => {
    await ensureCsrfCookie();

    expect(api.get).toHaveBeenCalledTimes(1);
    expect(api.get).toHaveBeenCalledWith('/api/auth/csrf');
  });

  it('does not call the API when the XSRF-TOKEN cookie exists', async () => {
    document.cookie = 'XSRF-TOKEN=abc123; path=/';

    await ensureCsrfCookie();

    expect(api.get).not.toHaveBeenCalled();
  });
});
