import { beforeEach, describe, expect, it, vi } from 'vitest';
import { serverGet } from '@/shared/api/server';
import {
  getCategoryExpenseChanges,
  getCategoryExpenses,
  getMonthlySummary,
  getMonthlyTrend,
} from './statistics.server.api';

vi.mock('server-only', () => ({}));
vi.mock('@/shared/api/server', () => ({ serverGet: vi.fn() }));

describe('statistics server api', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('getMonthlySummary always sends yearMonth', async () => {
    await getMonthlySummary('2026-12');

    expect(serverGet).toHaveBeenCalledWith('/api/statistics/monthly-summary?yearMonth=2026-12');
  });

  it('getCategoryExpenses always sends yearMonth', async () => {
    await getCategoryExpenses('2026-12');

    expect(serverGet).toHaveBeenCalledWith('/api/statistics/category-expenses?yearMonth=2026-12');
  });

  it('getMonthlyTrend sends yearMonth and months', async () => {
    await getMonthlyTrend('2026-12', 12);

    expect(serverGet).toHaveBeenCalledWith('/api/statistics/monthly-trend?yearMonth=2026-12&months=12');
  });

  it('getCategoryExpenseChanges always sends yearMonth', async () => {
    await getCategoryExpenseChanges('2026-01');

    expect(serverGet).toHaveBeenCalledWith('/api/statistics/category-expense-changes?yearMonth=2026-01');
  });
});
