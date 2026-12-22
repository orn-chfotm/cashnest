import { describe, expect, it } from 'vitest';
import { getSavedToast } from './savedToast';

describe('getSavedToast (F6, F12, Q9)', () => {
  it('returns nothing when the saved date is the selected date', () => {
    expect(getSavedToast('2026-12-20', '2026-12-20')).toBeNull();
  });

  it('offers a link to another day of the same month', () => {
    expect(getSavedToast('2026-12-20', '2026-12-17')).toEqual({
      message: '12월 20일에 저장했습니다',
      actionLabel: '보기',
      href: '/calendar?month=2026-12&date=2026-12-20',
    });
  });

  it('offers a link to another month of the same year', () => {
    expect(getSavedToast('2026-11-30', '2026-12-17')).toEqual({
      message: '11월 30일에 저장했습니다',
      actionLabel: '보기',
      href: '/calendar?month=2026-11&date=2026-11-30',
    });
  });

  it('includes the year when the saved year differs from the selected year', () => {
    expect(getSavedToast('2027-01-05', '2026-12-17')).toEqual({
      message: '2027년 1월 5일에 저장했습니다',
      actionLabel: '보기',
      href: '/calendar?month=2027-01&date=2027-01-05',
    });
  });
});
