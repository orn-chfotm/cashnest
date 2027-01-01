import type { Candidate, CandidateDuplicate, CandidateError, CandidateField, UploadCategoryOption, UploadLedgerType } from '../types/upload.types';

/** 입력칸의 값. 빈 문자열은 '없음'이다. */
export interface CandidateValues {
  type: UploadLedgerType | '';
  ledgerDate: string;
  amount: string;
  categoryId: string;
  memo: string;
  paymentMethod: string;
}

export type CandidateFieldErrors = Partial<Record<CandidateField, string>>;

/** 거래 입력 폼의 검증 함수. `app/`에서 조립해 넘긴다. */
export type CandidateValidator = (values: CandidateValues & { type: UploadLedgerType }) => CandidateFieldErrors;

/** 서버가 알려 준 오류. `value`는 오류가 가리킨 값이며, 값을 고치면 오류가 사라진다. */
export interface CandidateServerError extends CandidateError {
  value: string;
}

export interface CandidateRow {
  rowNumber: number;
  values: CandidateValues;
  original: CandidateValues;
  excluded: boolean;
  decided: boolean;
  recommended: boolean;
  readErrors: CandidateServerError[];
  saveErrors: CandidateServerError[];
  duplicate: CandidateDuplicate | null;
}

export interface CandidateItem {
  row: CandidateRow;
  errors: CandidateError[];
  typeMissing: boolean;
  category: UploadCategoryOption | null;
  categoryMissing: boolean;
  savable: boolean;
  needsCheck: boolean;
}

export interface CandidateCounts {
  save: number;
  left: number;
  excluded: number;
  error: number;
  typeMissing: number;
  categoryMissing: number;
}

export function toCandidateRow(candidate: Candidate): CandidateRow {
  return null as unknown as CandidateRow;
}

export function deriveCandidate(
  row: CandidateRow,
  categories: UploadCategoryOption[],
  validate: CandidateValidator,
): CandidateItem {
  return { row, errors: [], typeMissing: false, category: null, categoryMissing: false, savable: false, needsCheck: false };
}

export function assignCategory(row: CandidateRow, category: UploadCategoryOption): CandidateRow {
  return row;
}

export function changeType(row: CandidateRow, type: UploadLedgerType): CandidateRow {
  return row;
}

export function countCandidates(items: CandidateItem[]): CandidateCounts {
  return { save: 0, left: 0, excluded: 0, error: 0, typeMissing: 0, categoryMissing: 0 };
}

export function isCandidateDirty(rows: CandidateRow[]): boolean {
  return false;
}
