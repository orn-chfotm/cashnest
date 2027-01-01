import type { CandidateField, UploadSaveItem } from '../types/upload.types';
import type { CandidateItem, CandidateRow, CandidateServerError } from './candidateRows';

const blankToNull = (value: string) => value.trim() || null;

/** 저장할 수 있는 행만 `rowNumber` 순서로 만든다. `rows`의 순서가 저장 실패의 `items[n]`이다. */
export function toSaveBatch(items: CandidateItem[]): { items: UploadSaveItem[]; rows: CandidateRow[] } {
  const rows = items
    .filter((item) => item.savable)
    .map((item) => item.row)
    .sort((a, b) => a.rowNumber - b.rowNumber);
  return {
    rows,
    items: rows.map(({ values }) => ({
      type: values.type || 'EXPENSE', // 저장할 수 있는 행은 유형이 있다
      categoryId: Number(values.categoryId),
      amount: Number(values.amount.trim()),
      ledgerDate: values.ledgerDate,
      memo: blankToNull(values.memo),
      paymentMethod: blankToNull(values.paymentMethod),
    })),
  };
}

const ITEM_FIELD = /^items\[(\d+)\]\.(\w+)$/;

// 거래일 범위 오류는 거래일 칸에 보인다
const FIELD_OF_DETAIL: Record<string, CandidateField> = {
  type: 'type',
  categoryId: 'categoryId',
  amount: 'amount',
  ledgerDate: 'ledgerDate',
  ledgerDateInRange: 'ledgerDate',
  isLedgerDateInRange: 'ledgerDate',
  memo: 'memo',
  paymentMethod: 'paymentMethod',
};

/** `details`의 위치를 보낸 행의 `rowNumber`로 바꾼다. 행을 찾지 못한 이유는 `others`에 담는다. */
export function mapSaveErrors(
  details: { field: string; reason: string }[],
  sentRows: CandidateRow[],
): { byRow: Map<number, CandidateServerError[]>; others: string[] } {
  const byRow = new Map<number, CandidateServerError[]>();
  const others: string[] = [];
  for (const { field, reason } of details) {
    const found = ITEM_FIELD.exec(field);
    const row = found ? sentRows[Number(found[1])] : undefined;
    const target = found ? FIELD_OF_DETAIL[found[2]] : undefined;
    if (!row || !target) {
      others.push(reason);
      continue;
    }
    byRow.set(row.rowNumber, [...(byRow.get(row.rowNumber) ?? []), { field: target, reason, value: row.values[target] }]);
  }
  return { byRow, others };
}
