import { describe, expect, it } from 'vitest';
import {
  getStatisticsTab,
  moveMonth,
  parseStatisticsQuery,
  toStatisticsHref,
  toStatisticsQuery,
  withMonths,
  withTab,
} from './statisticsQuery';

const NOW = new Date('2026-12-26T03:00:00Z');

describe('parseStatisticsQuery의 tab', () => {
  it('tab이 없으면 기본 탭(category)이다', () => {
    expect(getStatisticsTab(parseStatisticsQuery({}, NOW))).toBe('category');
  });

  it.each(['category', 'trend', 'changes'] as const)('허용 값 %s는 그대로 쓴다', (tab) => {
    expect(getStatisticsTab(parseStatisticsQuery({ tab }, NOW))).toBe(tab);
  });

  it.each(['abc', '', 'TREND', 'changes ', '1'])('잘못된 값 %s는 category로 처리한다', (tab) => {
    expect(getStatisticsTab(parseStatisticsQuery({ tab }, NOW))).toBe('category');
  });

  it('배열 값은 첫 값을 쓴다', () => {
    expect(getStatisticsTab(parseStatisticsQuery({ tab: ['trend', 'changes'] }, NOW))).toBe('trend');
  });
});

describe('toStatisticsQuery의 tab', () => {
  it('기본 탭이면 tab을 생략해 기존 출력을 유지한다', () => {
    expect(toStatisticsQuery({ month: '2026-12', months: 6 })).toBe('month=2026-12&months=6');
    expect(toStatisticsQuery({ month: '2026-12', months: 6, tab: 'category' })).toBe('month=2026-12&months=6');
  });

  it('다른 탭이면 tab을 붙인다', () => {
    expect(toStatisticsQuery({ month: '2026-12', months: 6, tab: 'trend' })).toBe('month=2026-12&months=6&tab=trend');
    expect(toStatisticsQuery({ month: '2026-12', months: 12, tab: 'changes' })).toBe(
      'month=2026-12&months=12&tab=changes',
    );
  });

  it('toStatisticsHref는 /statistics 경로를 붙인다', () => {
    expect(toStatisticsHref({ month: '2026-12', months: 6, tab: 'trend' })).toBe(
      '/statistics?month=2026-12&months=6&tab=trend',
    );
  });
});

describe('탭 전환과 유지', () => {
  it('탭을 바꿔도 month·months를 유지한다', () => {
    expect(withTab({ month: '2026-03', months: 12 }, 'changes')).toEqual({
      month: '2026-03',
      months: 12,
      tab: 'changes',
    });
  });

  it('월 이동은 tab을 유지한다', () => {
    expect(moveMonth({ month: '2026-12', months: 6, tab: 'trend' }, -1)).toEqual({
      month: '2026-11',
      months: 6,
      tab: 'trend',
    });
  });

  it('기간 전환은 tab을 유지한다', () => {
    expect(withMonths({ month: '2026-12', months: 6, tab: 'trend' }, 12)).toEqual({
      month: '2026-12',
      months: 12,
      tab: 'trend',
    });
  });
});
