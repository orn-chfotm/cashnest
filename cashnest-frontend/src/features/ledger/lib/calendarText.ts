import type { DayMarks } from './calendar';
import type { LedgerType } from '../types/ledger.types';

// Minimal skeleton (red step): the behaviour is added in the green commit.
export function formatSummaryLine(_marks: Pick<DayMarks, 'income' | 'expense' | 'count'>): string {
  return '';
}

export function formatCellAmount(_type: LedgerType, _amount: number): string {
  return '';
}

export function formatMonthTotal(_kind: 'income' | 'expense' | 'balance', _amount: number): string {
  return '';
}

export function describeDayMarks(_marks: DayMarks, _mode: 'amount' | 'dot'): string {
  return '';
}
