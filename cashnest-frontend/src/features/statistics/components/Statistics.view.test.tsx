import { cleanup, render, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import type {
  CategoryExpenseChangesResponse,
  CategoryExpensesResponse,
  MonthlySummaryResponse,
  MonthlyTrendResponse,
  StatisticsQuery,
} from '../types/statistics.types';
import { StatisticsView } from './Statistics.view';

afterEach(cleanup);

const summary: MonthlySummaryResponse = { yearMonth: '2026-12', income: 3250000, expense: 1284500, balance: 1965500 };
const categories: CategoryExpensesResponse = {
  yearMonth: '2026-12',
  totalExpense: 1284500,
  items: [
    { categoryId: 1, categoryName: '식비', color: '#EA580C', icon: 'UTENSILS', amount: 412300, ratio: 32.1 },
    { categoryId: 2, categoryName: '교통', color: '#3B82F6', icon: 'BUS', amount: 126400, ratio: 9.8 },
  ],
};
const trend: MonthlyTrendResponse = {
  items: [
    { yearMonth: '2026-11', income: 3200000, expense: 1020000 },
    { yearMonth: '2026-12', income: 3250000, expense: 1284500 },
  ],
};
const changes: CategoryExpenseChangesResponse = {
  yearMonth: '2026-12',
  previousYearMonth: '2026-11',
  items: [
    { categoryId: 3, categoryName: '쇼핑', color: '#EC4899', icon: 'SHOPPING_BAG', currentAmount: 184000, previousAmount: 62000, diff: 122000, changeRate: 196.8 },
    { categoryId: 4, categoryName: '문화·여가', color: '#A855F7', icon: 'CLAPPERBOARD', currentAmount: 72000, previousAmount: 0, diff: 72000, changeRate: null },
    { categoryId: 5, categoryName: '의료·건강', color: '#EF4444', icon: 'HEART_PULSE', currentAmount: 0, previousAmount: 47000, diff: -47000, changeRate: -100 },
  ],
};

function renderView(query: StatisticsQuery, overrides: Partial<Parameters<typeof StatisticsView>[0]> = {}) {
  return render(
    <StatisticsView
      query={query}
      summary={summary}
      categoryExpenses={categories}
      trend={trend}
      changes={changes}
      {...overrides}
    />,
  );
}

describe('StatisticsView 요약과 월 이동', () => {
  it('잔액·수입·지출을 BE 값 그대로 표기한다 (V2)', () => {
    renderView({ month: '2026-12', months: 6 });

    expect(screen.getByText('12월 잔액')).toBeTruthy();
    expect(screen.getAllByText('+1,965,500원').length).toBeGreaterThan(0);
    expect(screen.getAllByText('+3,250,000원').length).toBeGreaterThan(0);
    expect(screen.getAllByText('-1,284,500원').length).toBeGreaterThan(0);
    expect(screen.queryByText('지출이 수입보다 많습니다')).toBeNull();
  });

  it('잔액이 음수면 빨간색과 안내 문구를 보인다', () => {
    renderView(
      { month: '2026-12', months: 6 },
      { summary: { yearMonth: '2026-12', income: 820000, expense: 1284500, balance: -464500 } },
    );

    expect(screen.getByText('지출이 수입보다 많습니다')).toBeTruthy();
    const balance = screen.getAllByText('-464,500원')[0];
    expect(balance.className).toContain('text-[#b91c1c]');
  });

  it('월 이동 링크는 tab과 months를 유지한다 (V11)', () => {
    renderView({ month: '2026-01', months: 12, tab: 'trend' });

    expect(screen.getByRole('link', { name: '이전 달' }).getAttribute('href')).toBe(
      '/statistics?month=2025-12&months=12&tab=trend',
    );
    expect(screen.getByRole('link', { name: '다음 달' }).getAttribute('href')).toBe(
      '/statistics?month=2026-02&months=12&tab=trend',
    );
  });

  it('2000-01에서는 이전 달 이동이 비활성화된다', () => {
    renderView({ month: '2000-01', months: 6 });

    expect(screen.queryByRole('link', { name: '이전 달' })).toBeNull();
    expect(screen.getByRole('button', { name: '이전 달' }).hasAttribute('disabled')).toBe(true);
  });
});

describe('StatisticsView 탭', () => {
  it('탭 링크는 month·months를 유지하고 현재 탭만 aria-current다', () => {
    renderView({ month: '2026-03', months: 12 });

    const nav = screen.getByRole('navigation', { name: '통계 보기' });
    const category = within(nav).getByRole('link', { name: '카테고리' });
    const trendTab = within(nav).getByRole('link', { name: '월별 추이' });
    const changesTab = within(nav).getByRole('link', { name: '전월 대비' });

    expect(category.getAttribute('aria-current')).toBe('page');
    expect(trendTab.getAttribute('aria-current')).toBeNull();
    expect(category.getAttribute('href')).toBe('/statistics?month=2026-03&months=12');
    expect(trendTab.getAttribute('href')).toBe('/statistics?month=2026-03&months=12&tab=trend');
    expect(changesTab.getAttribute('href')).toBe('/statistics?month=2026-03&months=12&tab=changes');
  });

  it('tab=changes이면 전월 대비 탭이 현재 탭이다', () => {
    renderView({ month: '2026-12', months: 6, tab: 'changes' });

    const nav = screen.getByRole('navigation', { name: '통계 보기' });
    expect(within(nav).getByRole('link', { name: '전월 대비' }).getAttribute('aria-current')).toBe('page');
    expect(within(nav).getByRole('link', { name: '카테고리' }).getAttribute('aria-current')).toBeNull();
  });
});

describe('StatisticsView 카테고리 탭', () => {
  it('항목에 이름·ratio·금액을 표시하고 거래 검색으로 이동한다 (V3·V10)', () => {
    renderView({ month: '2026-12', months: 6 });

    const link = screen.getByRole('link', { name: /식비/ });
    expect(link.getAttribute('href')).toBe('/ledgers?type=EXPENSE&categoryId=1&from=2026-12-01&to=2026-12-31');
    expect(within(link).getByText('32.1%')).toBeTruthy();
    expect(within(link).getByText('412,300원')).toBeTruthy();
  });

  it('지출이 없으면 빈 상태 안내를 보인다 (V8)', () => {
    renderView(
      { month: '2026-12', months: 6 },
      { categoryExpenses: { yearMonth: '2026-12', totalExpense: 0, items: [] } },
    );

    expect(screen.getByText('이번 달 지출이 없습니다')).toBeTruthy();
  });
});

describe('StatisticsView 전월 대비 탭', () => {
  it('증감 부호·금액·changeRate·신규를 표시한다 (V5)', () => {
    renderView({ month: '2026-12', months: 6, tab: 'changes' });

    expect(screen.getByText('11월 → 12월 · |변화액| 큰 순')).toBeTruthy();
    const shopping = screen.getByRole('link', { name: /쇼핑/ });
    expect(within(shopping).getByText(/▲/)).toBeTruthy();
    expect(within(shopping).getByText(/\+122,000원/)).toBeTruthy();
    expect(within(shopping).getByText('+196.8%')).toBeTruthy();
    expect(shopping.getAttribute('href')).toBe('/ledgers?type=EXPENSE&categoryId=3&from=2026-12-01&to=2026-12-31');

    expect(within(screen.getByRole('link', { name: /문화·여가/ })).getByText('신규')).toBeTruthy();

    const medical = screen.getByRole('link', { name: /의료·건강/ });
    expect(within(medical).getByText(/▼/)).toBeTruthy();
    expect(within(medical).getByText(/-47,000원/)).toBeTruthy();
    expect(within(medical).getByText('-100.0%')).toBeTruthy();
  });

  it('비교할 지출이 없으면 빈 상태 안내를 보인다 (V8)', () => {
    renderView(
      { month: '2026-12', months: 6, tab: 'changes' },
      { changes: { yearMonth: '2026-12', previousYearMonth: '2026-11', items: [] } },
    );

    expect(screen.getByText('비교할 지출이 없습니다')).toBeTruthy();
  });
});
