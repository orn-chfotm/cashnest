import type { LedgerType } from '../types/ledger.types';
import type { DayMarks } from './calendar';
import { formatWon } from './ledgerFormat';

// Summary line of the selected day, drawn from its daily-summary item (H6): '지출 -6,250원 · 2건'.
// Income only when there is some; expense also when both are 0 (a day without an item shows 0 won).
export function formatSummaryLine({ income, expense, count }: Pick<DayMarks, 'income' | 'expense' | 'count'>): string {
  const parts: string[] = [];
  if (income > 0) {
    parts.push(`수입 +${formatWon(income)}`);
  }
  if (expense > 0 || income === 0) {
    parts.push(expense > 0 ? `지출 -${formatWon(expense)}` : '지출 0원');
  }
  parts.push(`${count}건`);
  return parts.join(' · ');
}

// Desktop day cell amount: signed, without the won unit to fit the cell (H4)
export function formatCellAmount(type: LedgerType, amount: number): string {
  return `${type === 'INCOME' ? '+' : '-'}${formatWon(amount).slice(0, -1)}`;
}

// Month head totals (H11). Income +, expense -, the balance by its own sign, 0 without a sign.
export function formatMonthTotal(kind: 'income' | 'expense' | 'balance', amount: number): string {
  if (amount === 0) {
    return '0원';
  }
  const negative = kind === 'expense' || (kind === 'balance' && amount < 0);
  return `${negative ? '-' : '+'}${formatWon(Math.abs(amount))}`;
}

// The part of a day cell's accessible name that tells what the cell holds: the amounts on desktop,
// only whether income and expense exist on mobile where the cell shows dots (H4).
export function describeDayMarks(marks: DayMarks, mode: 'amount' | 'dot'): string {
  const parts: string[] = [];
  if (marks.hasIncomeDot) {
    parts.push(mode === 'amount' ? `수입 ${formatMonthTotal('income', marks.income)}` : '수입 있음');
  }
  if (marks.hasExpenseDot) {
    parts.push(mode === 'amount' ? `지출 ${formatMonthTotal('expense', marks.expense)}` : '지출 있음');
  }
  return parts.join(', ');
}
