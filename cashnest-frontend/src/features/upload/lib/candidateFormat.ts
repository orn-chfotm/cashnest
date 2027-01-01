import type { CandidateDuplicate, CandidateField, UploadLedgerType } from '../types/upload.types';
import type { CandidateValues } from './candidateRows';

const number = new Intl.NumberFormat('ko-KR');
const monthDay = new Intl.DateTimeFormat('ko-KR', { timeZone: 'Asia/Seoul', month: 'long', day: 'numeric' });

export const NO_TYPE_LABEL = '유형 없음';
export const TYPE_LABEL: Record<UploadLedgerType, string> = { EXPENSE: '지출', INCOME: '수입' };
export const FIELD_LABEL: Record<CandidateField, string> = {
  type: '유형',
  ledgerDate: '날짜',
  amount: '금액',
  categoryId: '카테고리',
  memo: '메모',
  paymentMethod: '결제수단',
};

export const formatCount = (count: number) => number.format(count);
export const formatAmount = (amount: number) => `${number.format(amount)}원`;
export const formatSum = (sum: number) => `${sum > 0 ? '+' : ''}${number.format(sum)}원`;
export const formatSeoulMonthDay = (iso: string) => monthDay.format(new Date(iso));

const readable = (amount: string) => (/^\d+$/.test(amount) ? number.format(Number(amount)) : amount);

/** 목록의 금액. 정수가 아닌 값은 적은 그대로 보인다. */
export function formatSignedAmount(amount: string, type: UploadLedgerType | ''): string {
  if (!amount) return '';
  const sign = type === 'INCOME' ? '+' : type === 'EXPENSE' ? '-' : '';
  return `${sign}${readable(amount)}`;
}

export interface CandidateCompare {
  columns: string[];
  rows: { label: string; cells: string[] }[];
  more: number;
}

/** 비교표. 첫 열은 이 행의 고친 값, 나머지는 서버가 보낸 상대다. */
export function buildCompare(
  values: CandidateValues,
  categoryName: string | null,
  duplicate: CandidateDuplicate,
): CandidateCompare {
  const { matches, matchCount } = duplicate;
  const ledgerTotal = matches.filter((match) => match.source === 'LEDGER').length;
  let ledgerIndex = 0;
  const titles = matches.map((match) => {
    if (match.source === 'FILE') return `이 파일의 ${match.rowNumber}행`;
    ledgerIndex += 1;
    return ledgerTotal > 1 ? `내 가계부 ${ledgerIndex}` : '내 가계부의 비슷한 거래';
  });
  const typeLabel = (type: UploadLedgerType | '' | null) => (type ? TYPE_LABEL[type] : NO_TYPE_LABEL);
  const amountText = values.amount ? `${readable(values.amount)}원` : '';

  return {
    columns: ['이 파일의 행', ...titles],
    rows: [
      { label: '유형', cells: [typeLabel(values.type), ...matches.map((match) => typeLabel(match.type))] },
      { label: '날짜', cells: [values.ledgerDate, ...matches.map((match) => match.ledgerDate)] },
      { label: '금액', cells: [amountText, ...matches.map((match) => formatAmount(match.amount))] },
      { label: '카테고리', cells: [categoryName ?? '', ...matches.map((match) => match.categoryName ?? '')] },
      { label: '메모', cells: [values.memo, ...matches.map((match) => match.memo ?? '')] },
    ],
    more: Math.max(matchCount - matches.length, 0),
  };
}
