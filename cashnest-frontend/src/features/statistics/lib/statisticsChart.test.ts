import { describe, expect, it } from 'vitest';
import { toDonutSlices, toTrendBars } from './statisticsChart';

describe('toDonutSlices', () => {
  it('maps category expenses to plain slices keeping the BE order and ratio', () => {
    const slices = toDonutSlices([
      { categoryId: 1, categoryName: '식비', color: '#F97316', icon: 'UTENSILS', amount: 400000, ratio: 23.5 },
      { categoryId: 2, categoryName: '교통', color: '#3B82F6', icon: 'BUS', amount: 100000, ratio: 5.9 },
    ]);

    expect(slices).toEqual([
      { categoryId: 1, name: '식비', value: 400000, color: '#F97316', icon: 'UTENSILS', ratio: 23.5 },
      { categoryId: 2, name: '교통', value: 100000, color: '#3B82F6', icon: 'BUS', ratio: 5.9 },
    ]);
  });

  it('returns an empty array for no items', () => {
    expect(toDonutSlices([])).toEqual([]);
  });
});

describe('toTrendBars', () => {
  it('keeps the order and adds a month label', () => {
    expect(
      toTrendBars([
        { yearMonth: '2026-12', income: 3000000, expense: 1700000 },
        { yearMonth: '2027-01', income: 0, expense: 0 },
      ]),
    ).toEqual([
      { yearMonth: '2026-12', label: '12월', income: 3000000, expense: 1700000 },
      { yearMonth: '2027-01', label: '1월', income: 0, expense: 0 },
    ]);
  });
});
