import { beforeEach, describe, expect, it, vi } from 'vitest';
import { serverGet } from '@/shared/api/server';
import { getCategories } from './category.server.api';

vi.mock('server-only', () => ({}));
vi.mock('@/shared/api/server', () => ({ serverGet: vi.fn() }));

const result = {
  ok: true as const,
  data: [{ id: 1, type: 'EXPENSE' as const, name: 'food', color: 'ORANGE' as const, icon: 'UTENSILS' as const }],
};

describe('getCategories', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('gets /api/categories?type=EXPENSE with serverGet when a type is given', async () => {
    vi.mocked(serverGet).mockResolvedValue(result);

    await expect(getCategories('EXPENSE')).resolves.toEqual(result);

    expect(serverGet).toHaveBeenCalledWith('/api/categories?type=EXPENSE');
  });

  it('gets /api/categories without a query when no type is given', async () => {
    vi.mocked(serverGet).mockResolvedValue(result);

    await getCategories();

    expect(serverGet).toHaveBeenCalledWith('/api/categories');
  });
});
