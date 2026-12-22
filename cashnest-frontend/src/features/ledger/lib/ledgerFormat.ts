import type { LedgerType } from '../types/ledger.types';

// 12000 -> '12,000원'. Amounts are positive integers (BIGINT), so a regex on the digits is enough.
export function formatWon(amount: number): string {
  return `${String(amount).replace(/\B(?=(\d{3})+(?!\d))/g, ',')}원`;
}

// Expense -12,000원 / income +3,200,000원. The sign is display only (the stored amount is positive).
export function formatSignedWon(type: LedgerType, amount: number): string {
  return `${type === 'EXPENSE' ? '-' : '+'}${formatWon(amount)}`;
}
