import { describe, expect, it } from 'vitest';
import type { Candidate, UploadCategoryOption } from '../types/upload.types';
import { deriveCandidate, toCandidateRow } from './candidateRows';
import { mapSaveErrors, toSaveBatch } from './candidateSave';

const CATEGORIES: UploadCategoryOption[] = [{ id: 1, type: 'EXPENSE', name: '식비', color: '#F97316', icon: 'UTENSILS' }];

function candidate(rowNumber: number, overrides: Partial<Candidate> = {}): Candidate {
  return {
    rowNumber,
    type: 'EXPENSE',
    ledgerDate: '2026-12-01',
    amount: rowNumber * 100,
    categoryId: 1,
    categoryRecommended: false,
    memo: '  ',
    paymentMethod: ' 카드 ',
    errors: [],
    duplicate: null,
    ...overrides,
  };
}

const items = [candidate(9), candidate(2), candidate(5, { categoryId: null }), candidate(7)].map((source) =>
  deriveCandidate(toCandidateRow(source), CATEGORIES, () => ({})),
);

describe('toSaveBatch', () => {
  it('sends only savable rows in rowNumber order and converts the values', () => {
    const batch = toSaveBatch(items);

    expect(batch.rows.map((row) => row.rowNumber)).toEqual([2, 7, 9]);
    expect(batch.items[0]).toEqual({
      type: 'EXPENSE',
      categoryId: 1,
      amount: 200,
      ledgerDate: '2026-12-01',
      memo: null,
      paymentMethod: '카드',
    });
  });
});

describe('mapSaveErrors', () => {
  it('turns the position in the sent array into the rowNumber', () => {
    const { rows } = toSaveBatch(items);

    const result = mapSaveErrors(
      [
        { field: 'items[1].amount', reason: '금액 오류' },
        { field: 'items[2].ledgerDateInRange', reason: '범위 오류' },
        { field: 'items', reason: '한 번에 1000건까지' },
      ],
      rows,
    );

    expect(result.byRow.get(7)).toEqual([{ field: 'amount', reason: '금액 오류', value: '700' }]);
    expect(result.byRow.get(9)).toEqual([{ field: 'ledgerDate', reason: '범위 오류', value: '2026-12-01' }]);
    expect(result.others).toEqual(['한 번에 1000건까지']);
  });
});
