import { beforeEach, describe, expect, it, vi } from 'vitest';
import { api } from '@/shared/api/client';
import { getLedgerDayPage } from './ledgerDay.api';

vi.mock('@/shared/api/client', () => ({ api: { get: vi.fn() } }));

const page = { items: [], page: 1, size: 100, totalElements: 130, totalPages: 2 };

describe('getLedgerDayPage (H6)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('gets one day with size 100 and the page number, returning the unwrapped page', async () => {
    vi.mocked(api.get).mockResolvedValue({ status: 200, data: { data: page } });

    await expect(getLedgerDayPage('2026-12-17', 1)).resolves.toEqual(page);

    expect(api.get).toHaveBeenCalledWith('/api/ledgers', {
      params: { from: '2026-12-17', to: '2026-12-17', size: 100, page: 1 },
    });
  });
});
