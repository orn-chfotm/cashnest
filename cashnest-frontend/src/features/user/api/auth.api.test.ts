import { beforeEach, describe, expect, it, vi } from 'vitest';
import { api } from '@/shared/api/client';
import { login, logout, signup } from './auth.api';
import { ensureCsrfCookie } from './csrf.api';

vi.mock('@/shared/api/client', () => ({ api: { post: vi.fn() } }));
vi.mock('./csrf.api', () => ({ ensureCsrfCookie: vi.fn(async () => {}) }));

const values = { email: 'user@example.com', password: 'abcd1234!@#$' };

describe('auth api', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('signup posts the values after ensuring the CSRF cookie and returns id and email', async () => {
    vi.mocked(api.post).mockResolvedValue({ status: 201, data: { data: { id: 1, email: values.email } } });

    const result = await signup(values);

    expect(result).toEqual({ id: 1, email: 'user@example.com' });
    expect(api.post).toHaveBeenCalledWith('/api/auth/signup', values);
    expect(ensureCsrfCookie).toHaveBeenCalledTimes(1);
    expect(vi.mocked(ensureCsrfCookie).mock.invocationCallOrder[0]).toBeLessThan(
      vi.mocked(api.post).mock.invocationCallOrder[0],
    );
  });

  it('login posts the values after ensuring the CSRF cookie', async () => {
    vi.mocked(api.post).mockResolvedValue({ status: 204, data: '' });

    await login(values);

    expect(api.post).toHaveBeenCalledWith('/api/auth/login', values);
    expect(ensureCsrfCookie).toHaveBeenCalledTimes(1);
    expect(vi.mocked(ensureCsrfCookie).mock.invocationCallOrder[0]).toBeLessThan(
      vi.mocked(api.post).mock.invocationCallOrder[0],
    );
  });

  it('logout posts to /api/auth/logout and then moves the page to /login', async () => {
    vi.mocked(api.post).mockResolvedValue({ status: 204, data: '' });
    const assign = vi.fn();
    vi.stubGlobal('location', { ...window.location, assign });

    await logout();

    expect(api.post).toHaveBeenCalledWith('/api/auth/logout');
    expect(assign).toHaveBeenCalledTimes(1);
    expect(assign).toHaveBeenCalledWith('/login');
    expect(vi.mocked(api.post).mock.invocationCallOrder[0]).toBeLessThan(assign.mock.invocationCallOrder[0]);
    vi.unstubAllGlobals();
  });
});
