import type {
  Candidate,
  CandidateDuplicate,
  CandidateError,
  CandidateField,
  UploadCategoryOption,
  UploadLedgerType,
} from '../types/upload.types';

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
  decided: boolean; // 수정 팝업의 단추로 정리한 행
  recommended: boolean;
  readErrors: CandidateServerError[]; // 후보 조회의 오류
  saveErrors: CandidateServerError[]; // 저장 실패의 오류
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

// 유형과 카테고리가 비어 있는 것은 오류가 아니라 따로 센다. 검증 함수에서는 아래 항목만 쓴다
const VALIDATED_FIELDS = ['ledgerDate', 'amount', 'memo', 'paymentMethod'] as const;
const FIELD_ORDER: CandidateField[] = ['type', 'ledgerDate', 'amount', 'categoryId', 'memo', 'paymentMethod'];

export function toCandidateRow(candidate: Candidate): CandidateRow {
  const values: CandidateValues = {
    type: candidate.type ?? '',
    ledgerDate: candidate.ledgerDate ?? '',
    amount: candidate.amount === null ? '' : String(candidate.amount),
    categoryId: candidate.categoryId === null ? '' : String(candidate.categoryId),
    memo: candidate.memo ?? '',
    paymentMethod: candidate.paymentMethod ?? '',
  };
  return {
    rowNumber: candidate.rowNumber,
    values,
    original: values,
    excluded: false,
    decided: false,
    recommended: candidate.categoryRecommended,
    readErrors: candidate.errors.map((error) => ({ ...error, value: values[error.field] })),
    saveErrors: [],
    duplicate: candidate.duplicate,
  };
}

export function deriveCandidate(
  row: CandidateRow,
  categories: UploadCategoryOption[],
  validate: CandidateValidator,
): CandidateItem {
  const { values } = row;
  const errors: CandidateError[] = [...row.readErrors, ...row.saveErrors]
    .filter((error) => values[error.field] === error.value)
    .map(({ field, reason }) => ({ field, reason }));

  const found = validate({ ...values, type: values.type || 'EXPENSE' });
  for (const field of VALIDATED_FIELDS) {
    const reason = found[field];
    if (reason && !errors.some((error) => error.field === field)) {
      errors.push({ field, reason });
    }
  }
  errors.sort((a, b) => FIELD_ORDER.indexOf(a.field) - FIELD_ORDER.indexOf(b.field));

  const category =
    categories.find((option) => String(option.id) === values.categoryId && (!values.type || option.type === values.type)) ??
    null;
  const typeMissing = values.type === '';
  const categoryMissing = category === null;
  const hasError = errors.length > 0;

  return {
    row,
    errors,
    typeMissing,
    category,
    categoryMissing,
    savable: !row.excluded && !hasError && !typeMissing && !categoryMissing,
    needsCheck: !(row.excluded && row.decided) && (hasError || typeMissing || (row.duplicate !== null && !row.decided)),
  };
}

/** 카테고리를 지정한다. 유형이 없는 행은 유형도 정하고, 유형이 다른 행은 그대로 둔다. */
export function assignCategory(row: CandidateRow, category: UploadCategoryOption): CandidateRow {
  if (row.values.type && row.values.type !== category.type) {
    return row;
  }
  return { ...row, values: { ...row.values, type: category.type, categoryId: String(category.id) } };
}

/** 유형을 바꾸면 카테고리가 비워진다. */
export function changeType(row: CandidateRow, type: UploadLedgerType): CandidateRow {
  if (row.values.type === type) {
    return row;
  }
  return { ...row, values: { ...row.values, type, categoryId: '' } };
}

/** 빠지는 행은 직접 뺀 것, 오류, 유형 없음, 카테고리 없음 순서에서 처음 맞는 것 하나로만 센다. */
export function countCandidates(items: CandidateItem[]): CandidateCounts {
  const counts = { save: 0, left: 0, excluded: 0, error: 0, typeMissing: 0, categoryMissing: 0 };
  for (const item of items) {
    if (item.savable) {
      counts.save += 1;
      continue;
    }
    counts.left += 1;
    if (item.row.excluded) counts.excluded += 1;
    else if (item.errors.length > 0) counts.error += 1;
    else if (item.typeMissing) counts.typeMissing += 1;
    else counts.categoryMissing += 1;
  }
  return counts;
}

const VALUE_KEYS: (keyof CandidateValues)[] = ['type', 'ledgerDate', 'amount', 'categoryId', 'memo', 'paymentMethod'];

export const isSameValues = (a: CandidateValues, b: CandidateValues) => VALUE_KEYS.every((key) => a[key] === b[key]);

/** 처음 읽은 후보에서 고치거나 빼거나 정리한 것이 있는지 본다. */
export function isCandidateDirty(rows: CandidateRow[]): boolean {
  return rows.some((row) => row.excluded || row.decided || !isSameValues(row.values, row.original));
}
