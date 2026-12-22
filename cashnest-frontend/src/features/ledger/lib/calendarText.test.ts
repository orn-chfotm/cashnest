import { describe, expect, it } from 'vitest';
import { describeDayMarks, formatCellAmount, formatMonthTotal, formatSummaryLine } from './calendarText';

describe('formatSummaryLine (H6, Q14)', () => {
  it('shows only the expense and the count when there is no income', () => {
    expect(formatSummaryLine({ income: 0, expense: 6250, count: 2 })).toBe('지출 -6,250원 · 2건');
  });

  it('shows the income first when the day has both', () => {
    expect(formatSummaryLine({ income: 3200000, expense: 6250, count: 3 })).toBe(
      '수입 +3,200,000원 · 지출 -6,250원 · 3건',
    );
  });

  it('shows only the income when there is no expense', () => {
    expect(formatSummaryLine({ income: 3200000, expense: 0, count: 1 })).toBe('수입 +3,200,000원 · 1건');
  });

  it('shows 0 won for a day without a daily-summary item', () => {
    expect(formatSummaryLine({ income: 0, expense: 0, count: 0 })).toBe('지출 0원 · 0건');
  });
});

describe('formatCellAmount (H4)', () => {
  it('prefixes the sign and drops the won unit to fit the cell', () => {
    expect(formatCellAmount('INCOME', 3200000)).toBe('+3,200,000');
    expect(formatCellAmount('EXPENSE', 6250)).toBe('-6,250');
    expect(formatCellAmount('EXPENSE', 500)).toBe('-500');
  });
});

describe('formatMonthTotal (H11)', () => {
  it('signs income +, expense - and shows 0 as plain 0원', () => {
    expect(formatMonthTotal('income', 3250000)).toBe('+3,250,000원');
    expect(formatMonthTotal('expense', 162900)).toBe('-162,900원');
    expect(formatMonthTotal('income', 0)).toBe('0원');
    expect(formatMonthTotal('expense', 0)).toBe('0원');
  });

  it('signs the balance by its own sign', () => {
    expect(formatMonthTotal('balance', 3087100)).toBe('+3,087,100원');
    expect(formatMonthTotal('balance', -12000)).toBe('-12,000원');
    expect(formatMonthTotal('balance', 0)).toBe('0원');
  });
});

describe('describeDayMarks (H4 accessible name)', () => {
  const both = { income: 50000, expense: 6250, count: 2, hasIncomeDot: true, hasExpenseDot: true };
  const expenseOnly = { income: 0, expense: 6250, count: 1, hasIncomeDot: false, hasExpenseDot: true };
  const none = { income: 0, expense: 0, count: 0, hasIncomeDot: false, hasExpenseDot: false };

  it('desktop: names the amounts', () => {
    expect(describeDayMarks(both, 'amount')).toBe('수입 +50,000원, 지출 -6,250원');
    expect(describeDayMarks(expenseOnly, 'amount')).toBe('지출 -6,250원');
  });

  it('mobile: names only whether income and expense exist', () => {
    expect(describeDayMarks(both, 'dot')).toBe('수입 있음, 지출 있음');
    expect(describeDayMarks(expenseOnly, 'dot')).toBe('지출 있음');
  });

  it('is empty for a day without transactions', () => {
    expect(describeDayMarks(none, 'amount')).toBe('');
    expect(describeDayMarks(none, 'dot')).toBe('');
  });
});
