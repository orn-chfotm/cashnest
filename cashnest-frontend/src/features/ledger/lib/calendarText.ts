import type { LedgerType } from '../types/ledger.types';
import type { DayMarks } from './calendar';
import { formatWon } from './ledgerFormat';

// 선택한 날짜의 요약 줄. 그날의 daily-summary 항목으로 만든다 (H6): '지출 -6,250원 · 2건'.
// 수입은 있을 때만 보여주고, 지출은 둘 다 0일 때도 보여준다(항목이 없는 날은 0원으로 표시).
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

// 데스크톱 날짜 칸의 금액: 부호를 붙이고, 칸에 맞도록 원 단위는 뺀다 (H4)
export function formatCellAmount(type: LedgerType, amount: number): string {
  return `${type === 'INCOME' ? '+' : '-'}${formatWon(amount).slice(0, -1)}`;
}

// 월 헤더 합계 (H11). 수입은 +, 지출은 -, 잔액은 자기 부호를 따르고, 0은 부호 없이 표시한다.
export function formatMonthTotal(kind: 'income' | 'expense' | 'balance', amount: number): string {
  if (amount === 0) {
    return '0원';
  }
  const negative = kind === 'expense' || (kind === 'balance' && amount < 0);
  return `${negative ? '-' : '+'}${formatWon(Math.abs(amount))}`;
}

// 날짜 칸의 접근 가능한 이름 중 칸에 무엇이 들어 있는지 알려 주는 부분: 데스크톱은 금액,
// 칸이 점을 보여주는 모바일은 수입과 지출이 있는지 여부만 알려 준다 (H4).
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
