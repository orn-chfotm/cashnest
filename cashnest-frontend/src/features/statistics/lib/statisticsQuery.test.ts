import { describe, expect, it } from 'vitest';
import {
  getAdjacentMonths,
  moveMonth,
  parseStatisticsQuery,
  toStatisticsQuery,
  withMonths,
} from './statisticsQuery';

// 2026-12-26 12:00 KST
const NOW = new Date('2026-12-26T03:00:00Z');

describe('parseStatisticsQuery', () => {
  it('uses the current Seoul month and 6 months when params are missing', () => {
    expect(parseStatisticsQuery({}, NOW)).toEqual({ month: '2026-12', months: 6 });
  });

  it('uses the Seoul month near the UTC date boundary', () => {
    expect(parseStatisticsQuery({}, new Date('2026-11-30T16:00:00Z'))).toEqual({ month: '2026-12', months: 6 });
  });

  it('keeps a valid month', () => {
    expect(parseStatisticsQuery({ month: '2026-03' }, NOW).month).toBe('2026-03');
  });

  it.each(['abc', '2026-13', '2026-00', '2026-3', '2026-03-01', '', '1999-12', '2100-01'])(
    'falls back to the current month for %s',
    (month) => {
      expect(parseStatisticsQuery({ month }, NOW).month).toBe('2026-12');
    },
  );

  it('accepts the range boundaries 2000-01 and 2099-12', () => {
    expect(parseStatisticsQuery({ month: '2000-01' }, NOW).month).toBe('2000-01');
    expect(parseStatisticsQuery({ month: '2099-12' }, NOW).month).toBe('2099-12');
  });

  it('uses the first value of an array param', () => {
    expect(parseStatisticsQuery({ month: ['2026-02', '2026-03'] }, NOW).month).toBe('2026-02');
  });

  it('accepts only 6 and 12 for months', () => {
    expect(parseStatisticsQuery({ months: '6' }, NOW).months).toBe(6);
    expect(parseStatisticsQuery({ months: '12' }, NOW).months).toBe(12);
    expect(parseStatisticsQuery({ months: '9' }, NOW).months).toBe(6);
    expect(parseStatisticsQuery({ months: '5' }, NOW).months).toBe(6);
    expect(parseStatisticsQuery({ months: '13' }, NOW).months).toBe(6);
    expect(parseStatisticsQuery({ months: 'abc' }, NOW).months).toBe(6);
    expect(parseStatisticsQuery({ months: '012' }, NOW).months).toBe(6);
  });
});

describe('getAdjacentMonths / moveMonth', () => {
  it('moves across the year boundary', () => {
    expect(getAdjacentMonths('2026-01')).toEqual({ prev: '2025-12', next: '2026-02' });
    expect(getAdjacentMonths('2026-12')).toEqual({ prev: '2026-11', next: '2027-01' });
  });

  it('blocks moving before 2000-01 and after 2099-12', () => {
    expect(getAdjacentMonths('2000-01').prev).toBeNull();
    expect(getAdjacentMonths('2000-01').next).toBe('2000-02');
    expect(getAdjacentMonths('2099-12').next).toBeNull();
    expect(getAdjacentMonths('2099-12').prev).toBe('2099-11');
  });

  it('keeps months when moving the month', () => {
    expect(moveMonth({ month: '2026-01', months: 12 }, -1)).toEqual({ month: '2025-12', months: 12 });
    expect(moveMonth({ month: '2026-12', months: 6 }, 1)).toEqual({ month: '2027-01', months: 6 });
  });

  it('returns null when the move is not possible', () => {
    expect(moveMonth({ month: '2000-01', months: 6 }, -1)).toBeNull();
    expect(moveMonth({ month: '2099-12', months: 6 }, 1)).toBeNull();
  });
});

describe('toStatisticsQuery / withMonths', () => {
  it('builds a query string with month and months', () => {
    expect(toStatisticsQuery({ month: '2026-12', months: 6 })).toBe('month=2026-12&months=6');
  });

  it('keeps month when switching the period', () => {
    expect(withMonths({ month: '2026-03', months: 6 }, 12)).toEqual({ month: '2026-03', months: 12 });
    expect(toStatisticsQuery(withMonths({ month: '2026-03', months: 6 }, 12))).toBe('month=2026-03&months=12');
  });
});
