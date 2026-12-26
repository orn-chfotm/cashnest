import type { ChangeKind } from '../types/statistics.types';

// 12000 -> '12,000원'. 캘린더(ledger)의 표기와 같은 결과다. 도메인끼리 import하지 않으므로 여기에 둔다.
export function formatWon(amount: number): string {
  const sign = amount < 0 ? '-' : '';
  return `${sign}${String(Math.abs(amount)).replace(/\B(?=(\d{3})+(?!\d))/g, ',')}원`;
}

/** 잔액: 음수만 '-' 부호를 붙인다. */
export function formatBalance(balance: number): string {
  return formatWon(balance);
}

/** BE가 준 ratio를 그대로 %로 표기한다(재계산하지 않고 소수 1자리로만 맞춘다). */
export function formatRatio(ratio: number): string {
  return `${ratio.toFixed(1)}%`;
}

export function getChangeKind(diff: number): ChangeKind {
  if (diff > 0) return 'increase';
  if (diff < 0) return 'decrease';
  return 'same';
}

/** 증감 금액: 증가 '+100,000원', 감소 '-50,000원', 변화 없음 '0원' */
export function formatDiff(diff: number): string {
  return getChangeKind(diff) === 'increase' ? `+${formatWon(diff)}` : formatWon(diff);
}

/** 증감률: null(전월 0원)은 '신규', 그 밖은 부호와 소수 1자리(-100.0% 포함) */
export function formatChangeRate(changeRate: number | null): string {
  if (changeRate === null) return '신규';
  const text = `${changeRate.toFixed(1)}%`;
  return changeRate > 0 ? `+${text}` : text;
}
