import type { LedgerType } from '../types/ledger.types';

// 12000 -> '12,000원'. 금액은 양의 정수(BIGINT)이므로 숫자에 정규식을 쓰면 충분하다.
export function formatWon(amount: number): string {
  return `${String(amount).replace(/\B(?=(\d{3})+(?!\d))/g, ',')}원`;
}

// 지출 -12,000원 / 수입 +3,200,000원. 부호는 표시용일 뿐이다(저장된 금액은 양수).
export function formatSignedWon(type: LedgerType, amount: number): string {
  return `${type === 'EXPENSE' ? '-' : '+'}${formatWon(amount)}`;
}
