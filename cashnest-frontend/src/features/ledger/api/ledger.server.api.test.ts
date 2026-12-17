import { beforeEach, describe, expect, it, vi } from 'vitest';
import { serverGet } from '@/shared/api/server';
import { getLedgerCalendar, searchLedgers } from './ledger.server.api';

vi.mock('server-only', () => ({}));
vi.mock('@/shared/api/server', () => ({ serverGet: vi.fn() }));

describe('ledger server api', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('searchLedgers gets /api/ledgers with the condition as a query', async () => {
    await searchLedgers({ from: '2026-12-01', to: '2026-12-31', keyword: '50%', page: 1 });

    expect(serverGet).toHaveBeenCalledWith('/api/ledgers?from=2026-12-01&to=2026-12-31&keyword=50%25&page=1');
  });

  it('searchLedgers gets /api/ledgers without a query for an empty condition', async () => {
    await searchLedgers({ page: 0 });

    expect(serverGet).toHaveBeenCalledWith('/api/ledgers');
  });

  it('searchLedgers can fetch one day with size 100', async () => {
    await searchLedgers({ from: '2026-12-17', to: '2026-12-17', size: 100, page: 0 });

    expect(serverGet).toHaveBeenCalledWith('/api/ledgers?from=2026-12-17&to=2026-12-17&size=100');
  });

  it('getLedgerCalendar always sends yearMonth from the query month (H1)', async () => {
    await getLedgerCalendar({ month: '2026-12', date: '2026-12-17' });

    expect(serverGet).toHaveBeenCalledWith('/api/statistics/daily-summary?yearMonth=2026-12');
  });
});
