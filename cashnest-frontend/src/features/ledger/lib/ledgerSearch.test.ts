import { describe, expect, it } from 'vitest';
import type { LedgerResponse } from '../types/ledger.types';
import { groupLedgersByDate, parseLedgerSearch, toSearchHref, toSearchQuery } from './ledgerSearch';

function ledger(id: number, ledgerDate: string): LedgerResponse {
  return {
    id,
    type: 'EXPENSE',
    amount: 1000,
    ledgerDate,
    categoryId: 1,
    categoryName: '식비',
    categoryColor: '#F97316',
    categoryIcon: 'UTENSILS',
    memo: null,
    paymentMethod: null,
    tags: [],
  };
}

describe('parseLedgerSearch (V1, V2)', () => {
  it('returns page 0 only for empty params', () => {
    expect(parseLedgerSearch({})).toEqual({ page: 0 });
  });

  it('parses every condition', () => {
    expect(
      parseLedgerSearch({
        from: '2026-12-01',
        to: '2026-12-31',
        type: 'EXPENSE',
        categoryId: '3',
        tagId: '7',
        keyword: '50%',
        page: '2',
      }),
    ).toEqual({
      from: '2026-12-01',
      to: '2026-12-31',
      type: 'EXPENSE',
      categoryId: 3,
      tagId: 7,
      keyword: '50%',
      page: 2,
    });
  });

  it('drops an unknown type and non-positive-integer ids', () => {
    expect(parseLedgerSearch({ type: 'SAVING', categoryId: 'x', tagId: '0' })).toEqual({ page: 0 });
    expect(parseLedgerSearch({ categoryId: '1.5', tagId: '-1' })).toEqual({ page: 0 });
  });

  it('falls back to page 0 for a bad page number', () => {
    expect(parseLedgerSearch({ page: 'x' }).page).toBe(0);
    expect(parseLedgerSearch({ page: '-1' }).page).toBe(0);
    expect(parseLedgerSearch({ page: '1.5' }).page).toBe(0);
  });

  it('drops empty values and uses the first of repeated params', () => {
    expect(parseLedgerSearch({ from: '', keyword: '  ' })).toEqual({ page: 0 });
    expect(parseLedgerSearch({ keyword: ['a_b', 'c'], page: ['1', '2'] })).toEqual({ keyword: 'a_b', page: 1 });
  });
});

describe('toSearchQuery (V2, data/01 rule 4)', () => {
  it('is empty for a condition without values', () => {
    expect(toSearchQuery({ page: 0 })).toBe('');
  });

  it('includes only set values in a fixed order, with the page number when above 0', () => {
    expect(
      toSearchQuery({
        from: '2026-12-01',
        to: '2026-12-31',
        type: 'EXPENSE',
        categoryId: 3,
        tagId: 7,
        keyword: '50%',
        page: 2,
      }),
    ).toBe('from=2026-12-01&to=2026-12-31&type=EXPENSE&categoryId=3&tagId=7&keyword=50%25&page=2');
  });

  it('keeps % and _ in the keyword as characters (only url-encoded)', () => {
    expect(toSearchQuery({ keyword: 'a_b', page: 0 })).toBe('keyword=a_b');
    expect(toSearchQuery({ keyword: '%', page: 0 })).toBe('keyword=%25');
  });

  it('adds size after the page when given (day list size=100)', () => {
    expect(toSearchQuery({ from: '2026-12-17', to: '2026-12-17', size: 100, page: 0 })).toBe(
      'from=2026-12-17&to=2026-12-17&size=100',
    );
  });

  it('round-trips through parseLedgerSearch', () => {
    const condition = { keyword: '50%_&a=b', type: 'INCOME' as const, categoryId: 4, page: 3 };
    const params = Object.fromEntries(new URLSearchParams(toSearchQuery(condition)));
    expect(parseLedgerSearch(params)).toEqual(condition);
  });
});

describe('toSearchHref', () => {
  it('is /ledgers without a query and with the query otherwise', () => {
    expect(toSearchHref({ page: 0 })).toBe('/ledgers');
    expect(toSearchHref({ type: 'EXPENSE', page: 1 })).toBe('/ledgers?type=EXPENSE&page=1');
  });
});

describe('groupLedgersByDate (V6)', () => {
  it('returns no group for no items', () => {
    expect(groupLedgersByDate([])).toEqual([]);
  });

  it('groups by date in first-seen order with a weekday heading', () => {
    const a = ledger(5, '2026-12-14');
    const b = ledger(4, '2026-12-14');
    const c = ledger(3, '2026-12-12');

    expect(groupLedgersByDate([a, b, c])).toEqual([
      { date: '2026-12-14', heading: '12월 14일 (월)', items: [a, b] },
      { date: '2026-12-12', heading: '12월 12일 (토)', items: [c] },
    ]);
  });

  it('groups only the items it is given (no merge across pages)', () => {
    const page2 = [ledger(2, '2026-12-12')];
    expect(groupLedgersByDate(page2)).toHaveLength(1);
  });
});
