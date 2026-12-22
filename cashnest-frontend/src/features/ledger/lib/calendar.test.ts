import { describe, expect, it } from 'vitest';
import {
  buildMonthGrid,
  getAdjacentMonths,
  getDayMarks,
  getMonthTotals,
  moveMonth,
  parseCalendarQuery,
  toCalendarHref,
} from './calendar';

const NOW = new Date('2026-12-17T03:00:00Z'); // Asia/Seoul 2026-12-17
const INITIAL = { month: '2026-12', date: '2026-12-17' };

describe('parseCalendarQuery (H2, Q11)', () => {
  it('opens this month with today selected when month and date are absent', () => {
    expect(parseCalendarQuery({}, NOW)).toEqual(INITIAL);
  });

  it('uses the Asia/Seoul today at the UTC 15:00 boundary', () => {
    expect(parseCalendarQuery({}, new Date('2026-12-31T15:00:00Z'))).toEqual({
      month: '2027-01',
      date: '2027-01-01',
    });
  });

  it('keeps a valid month and date', () => {
    expect(parseCalendarQuery({ month: '2026-11', date: '2026-11-05' }, NOW)).toEqual({
      month: '2026-11',
      date: '2026-11-05',
    });
  });

  it('selects the 1st when only another month is given, and today for this month', () => {
    expect(parseCalendarQuery({ month: '2026-11' }, NOW)).toEqual({ month: '2026-11', date: '2026-11-01' });
    expect(parseCalendarQuery({ month: '2026-12' }, NOW)).toEqual(INITIAL);
  });

  it('uses the first value when a param is repeated', () => {
    expect(parseCalendarQuery({ month: ['2026-11', 'x'], date: ['2026-11-05', 'y'] }, NOW)).toEqual({
      month: '2026-11',
      date: '2026-11-05',
    });
  });

  it.each([
    ['month format error', { month: 'abc', date: '2026-11-05' }],
    ['month 13', { month: '2026-13' }],
    ['month without zero pad', { month: '2026-1' }],
    ['month before range', { month: '1999-12', date: '1999-12-31' }],
    ['month after range', { month: '2100-01', date: '2100-01-01' }],
    ['date format error', { month: '2026-11', date: '2026-11-5' }],
    ['date that does not exist', { month: '2026-11', date: '2026-11-31' }],
    ['date outside the month', { month: '2026-11', date: '2026-12-05' }],
    ['date only', { date: '2026-11-05' }],
    ['empty values', { month: '', date: '' }],
  ])('falls back to the initial entry for %s', (_name, params) => {
    expect(parseCalendarQuery(params, NOW)).toEqual(INITIAL);
  });

  it('accepts the range boundaries 2000-01 and 2099-12', () => {
    expect(parseCalendarQuery({ month: '2000-01', date: '2000-01-01' }, NOW)).toEqual({
      month: '2000-01',
      date: '2000-01-01',
    });
    expect(parseCalendarQuery({ month: '2099-12', date: '2099-12-31' }, NOW)).toEqual({
      month: '2099-12',
      date: '2099-12-31',
    });
  });
});

describe('moveMonth (H2, H5, Q11)', () => {
  it('selects the 1st of another month', () => {
    expect(moveMonth('2026-12', 1, '2026-12-17')).toEqual({ month: '2027-01', date: '2027-01-01' });
    expect(moveMonth('2026-12', -1, '2026-12-17')).toEqual({ month: '2026-11', date: '2026-11-01' });
  });

  it('selects today when coming back to this month', () => {
    expect(moveMonth('2026-11', 1, '2026-12-17')).toEqual({ month: '2026-12', date: '2026-12-17' });
    expect(moveMonth('2027-01', -1, '2026-12-17')).toEqual({ month: '2026-12', date: '2026-12-17' });
  });

  it('wraps January and December across years', () => {
    expect(moveMonth('2026-01', -1, '2026-12-17')).toEqual({ month: '2025-12', date: '2025-12-01' });
    expect(moveMonth('2026-12', 1, '2026-12-17')?.month).toBe('2027-01');
  });

  it('returns null outside 2000-01..2099-12', () => {
    expect(moveMonth('2000-01', -1, '2026-12-17')).toBeNull();
    expect(moveMonth('2099-12', 1, '2026-12-17')).toBeNull();
    expect(moveMonth('2000-01', 1, '2026-12-17')).toEqual({ month: '2000-02', date: '2000-02-01' });
    expect(moveMonth('2099-12', -1, '2026-12-17')).toEqual({ month: '2099-11', date: '2099-11-01' });
  });
});

describe('getAdjacentMonths (H5)', () => {
  it('returns the previous and next month, wrapping the year', () => {
    expect(getAdjacentMonths('2026-12')).toEqual({ prev: '2026-11', next: '2027-01' });
    expect(getAdjacentMonths('2026-01')).toEqual({ prev: '2025-12', next: '2026-02' });
  });

  it('marks a button disabled (null) at the range ends', () => {
    expect(getAdjacentMonths('2000-01')).toEqual({ prev: null, next: '2000-02' });
    expect(getAdjacentMonths('2099-12')).toEqual({ prev: '2099-11', next: null });
  });
});

describe('toCalendarHref', () => {
  it('builds the calendar url with month and date', () => {
    expect(toCalendarHref({ month: '2026-12', date: '2026-12-20' })).toBe('/calendar?month=2026-12&date=2026-12-20');
  });
});

describe('buildMonthGrid (H3, Q13 Sunday start)', () => {
  it('puts blanks before the 1st equal to its weekday number', () => {
    const grid = buildMonthGrid('2026-12'); // 2026-12-01 is Tuesday
    expect(grid.leadingBlanks).toBe(2);
    expect(grid.daysInMonth).toBe(31);
    expect(grid.weekCount).toBe(5);
    expect(grid.cells).toHaveLength(35);
    expect(grid.cells.slice(0, 3)).toEqual([null, null, '2026-12-01']);
    expect(grid.cells[32]).toBe('2026-12-31');
    expect(grid.cells.slice(33)).toEqual([null, null]);
  });

  it('has no leading blank when the 1st is a Sunday and 4 weeks for a 28-day February', () => {
    const grid = buildMonthGrid('2026-02');
    expect(grid.leadingBlanks).toBe(0);
    expect(grid.daysInMonth).toBe(28);
    expect(grid.weekCount).toBe(4);
    expect(grid.cells[0]).toBe('2026-02-01');
    expect(grid.cells[27]).toBe('2026-02-28');
  });

  it('needs 6 weeks when the 1st is a Saturday of a 31-day month', () => {
    const grid = buildMonthGrid('2027-05'); // 2027-05-01 is Saturday
    expect(grid.leadingBlanks).toBe(6);
    expect(grid.weekCount).toBe(6);
    expect(grid.cells).toHaveLength(42);
  });

  it('uses 29 days in a leap February', () => {
    expect(buildMonthGrid('2028-02').daysInMonth).toBe(29);
  });
});

describe('getDayMarks (H4, Q14 dots)', () => {
  const items = [
    { date: '2026-12-01', income: 0, expense: 12000, count: 1 },
    { date: '2026-12-02', income: 3000, expense: 0, count: 1 },
    { date: '2026-12-03', income: 5, expense: 7, count: 2 },
  ];

  it('shows only the expense dot and amount for an expense-only day', () => {
    expect(getDayMarks(items, '2026-12-01')).toEqual({
      income: 0,
      expense: 12000,
      count: 1,
      hasIncomeDot: false,
      hasExpenseDot: true,
    });
  });

  it('shows only the income dot for an income-only day', () => {
    const marks = getDayMarks(items, '2026-12-02');
    expect(marks.hasIncomeDot).toBe(true);
    expect(marks.hasExpenseDot).toBe(false);
  });

  it('shows both dots when income and expense are both above 0', () => {
    const marks = getDayMarks(items, '2026-12-03');
    expect(marks.hasIncomeDot).toBe(true);
    expect(marks.hasExpenseDot).toBe(true);
  });

  it('has no dot and 0 amounts for a day without an item', () => {
    expect(getDayMarks(items, '2026-12-04')).toEqual({
      income: 0,
      expense: 0,
      count: 0,
      hasIncomeDot: false,
      hasExpenseDot: false,
    });
  });
});

describe('getMonthTotals (H11)', () => {
  it('sets the balance to income minus expense', () => {
    expect(getMonthTotals({ income: 3000000, expense: 1700000 })).toEqual({
      income: 3000000,
      expense: 1700000,
      balance: 1300000,
    });
  });

  it('allows a negative balance and an empty month', () => {
    expect(getMonthTotals({ income: 1000, expense: 3000 }).balance).toBe(-2000);
    expect(getMonthTotals({ income: 0, expense: 0 }).balance).toBe(0);
  });
});
