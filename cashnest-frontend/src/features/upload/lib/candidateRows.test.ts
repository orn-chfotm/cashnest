import { describe, expect, it } from 'vitest';
import type { Candidate, UploadCategoryOption } from '../types/upload.types';
import {
  assignCategory,
  changeType,
  countCandidates,
  deriveCandidate,
  isCandidateDirty,
  toCandidateRow,
  type CandidateValidator,
} from './candidateRows';

const FOOD: UploadCategoryOption = { id: 1, type: 'EXPENSE', name: '식비', color: '#F97316', icon: 'UTENSILS' };
const SALARY: UploadCategoryOption = { id: 3, type: 'INCOME', name: '월급', color: '#22C55E', icon: 'WALLET' };
const CATEGORIES = [FOOD, SALARY];

const validate: CandidateValidator = (values) => ({
  ...(/^[1-9]\d*$/.test(values.amount) ? {} : { amount: '금액 오류' }),
  ...(values.ledgerDate ? {} : { ledgerDate: '거래일을 입력해주세요.' }),
});

function candidate(overrides: Partial<Candidate> = {}): Candidate {
  return {
    rowNumber: 2,
    type: 'EXPENSE',
    ledgerDate: '2026-12-01',
    amount: 12000,
    categoryId: 1,
    categoryRecommended: true,
    memo: '가상분식',
    paymentMethod: '카드',
    errors: [],
    duplicate: null,
    ...overrides,
  };
}

const item = (overrides: Partial<Candidate> = {}) =>
  deriveCandidate(toCandidateRow(candidate(overrides)), CATEGORIES, validate);

describe('deriveCandidate', () => {
  it('is savable when type, date, amount, category exist and the validator passes', () => {
    expect(item()).toMatchObject({ savable: true, typeMissing: false, categoryMissing: false, errors: [] });
  });

  it('is not savable without type or category', () => {
    expect(item({ type: null, categoryId: null })).toMatchObject({ savable: false, typeMissing: true, errors: [] });
    expect(item({ categoryId: null })).toMatchObject({ savable: false, categoryMissing: true, errors: [] });
  });

  it('treats a category that is not in my list as missing', () => {
    expect(item({ categoryId: 99 }).categoryMissing).toBe(true);
  });

  it('applies the validator to the values', () => {
    expect(item({ amount: 0 }).errors).toEqual([{ field: 'amount', reason: '금액 오류' }]);
  });

  it('keeps the server reason for an unread value instead of the validator text, and starts the input empty', () => {
    const result = item({ ledgerDate: null, errors: [{ field: 'ledgerDate', reason: "'12월 삼일'은 날짜로 읽을 수 없습니다." }] });

    expect(result.row.values.ledgerDate).toBe('');
    expect(result.errors).toEqual([{ field: 'ledgerDate', reason: "'12월 삼일'은 날짜로 읽을 수 없습니다." }]);
    expect(result.savable).toBe(false);
  });

  it('drops a server error once the value of that field changes', () => {
    const row = toCandidateRow(candidate({ categoryId: null, errors: [{ field: 'categoryId', reason: '없는 카테고리' }] }));
    expect(deriveCandidate(row, CATEGORIES, validate).errors).toHaveLength(1);

    const fixed = deriveCandidate(assignCategory(row, FOOD), CATEGORIES, validate);

    expect(fixed.errors).toEqual([]);
    expect(fixed.savable).toBe(true);
  });
});

describe('assignCategory and changeType', () => {
  it('sets the type together with the category on a row without type', () => {
    const row = toCandidateRow(candidate({ type: null, categoryId: null }));

    expect(assignCategory(row, SALARY).values).toMatchObject({ type: 'INCOME', categoryId: '3' });
  });

  it('never changes the type of a row that already has one', () => {
    const row = toCandidateRow(candidate());

    expect(assignCategory(row, SALARY)).toBe(row);
  });

  it('clears the category when the type changes', () => {
    const row = toCandidateRow(candidate());

    expect(changeType(row, 'INCOME').values).toMatchObject({ type: 'INCOME', categoryId: '' });
    expect(changeType(row, 'EXPENSE')).toBe(row);
  });
});

describe('countCandidates', () => {
  it('counts each left-out row once in the order excluded, error, type, category', () => {
    const excludedWithEverything = {
      ...toCandidateRow(candidate({ rowNumber: 1, type: null, categoryId: null, amount: 0 })),
      excluded: true,
    };
    const items = [
      deriveCandidate(excludedWithEverything, CATEGORIES, validate),
      item({ rowNumber: 2, amount: 0, type: null, categoryId: null }),
      item({ rowNumber: 3, type: null, categoryId: null }),
      item({ rowNumber: 4, categoryId: null }),
      item({ rowNumber: 5 }),
    ];

    const counts = countCandidates(items);

    expect(counts).toEqual({ save: 1, left: 4, excluded: 1, error: 1, typeMissing: 1, categoryMissing: 1 });
    expect(counts.excluded + counts.error + counts.typeMissing + counts.categoryMissing).toBe(counts.left);
  });
});

describe('isCandidateDirty', () => {
  it('is false for the values as read and true after an edit or an exclusion', () => {
    const row = toCandidateRow(candidate());

    expect(isCandidateDirty([row])).toBe(false);
    expect(isCandidateDirty([{ ...row, excluded: true }])).toBe(true);
    expect(isCandidateDirty([{ ...row, values: { ...row.values, memo: '다름' } }])).toBe(true);
  });
});
