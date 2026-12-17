import { beforeEach, describe, expect, it, vi } from 'vitest';
import { serverGet } from '@/shared/api/server';
import { fetchMe } from './user.server.api';

vi.mock('server-only', () => ({}));
vi.mock('@/shared/api/server', () => ({ serverGet: vi.fn() }));

describe('fetchMe', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('gets /api/users/me with serverGet and returns its result', async () => {
    const result = { ok: true as const, data: { id: 1, email: 'admin@cashnest.local' } };
    vi.mocked(serverGet).mockResolvedValue(result);

    await expect(fetchMe()).resolves.toEqual(result);

    expect(serverGet).toHaveBeenCalledWith('/api/users/me');
  });
});
