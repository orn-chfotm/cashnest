import { describe, expect, it } from 'vitest';
import { getMonthRange, toCategoryExpenseHref } from './statisticsLink';

describe('getMonthRange', () => {
  it('returns the first and last day', () => {
    expect(getMonthRange('2026-12')).toEqual({ from: '2026-12-01', to: '2026-12-31' });
    expect(getMonthRange('2026-04')).toEqual({ from: '2026-04-01', to: '2026-04-30' });
    expect(getMonthRange('2026-02')).toEqual({ from: '2026-02-01', to: '2026-02-28' });
  });

  it('handles leap years', () => {
    expect(getMonthRange('2028-02').to).toBe('2028-02-29');
    expect(getMonthRange('2100-02').to).toBe('2100-02-28');
  });
});

describe('toCategoryExpenseHref', () => {
  it('links to the ledger search with the month range', () => {
    expect(toCategoryExpenseHref(7, '2026-12')).toBe(
      '/ledgers?type=EXPENSE&categoryId=7&from=2026-12-01&to=2026-12-31',
    );
  });

  it('uses the leap day for 2028-02', () => {
    expect(toCategoryExpenseHref(3, '2028-02')).toBe(
      '/ledgers?type=EXPENSE&categoryId=3&from=2028-02-01&to=2028-02-29',
    );
  });
});
