import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { LedgerResponse } from '../types/ledger.types';
import { LedgerDayListView } from './LedgerDayList.view';

afterEach(cleanup);

const ledger = (id: number, categoryName: string, amount: number): LedgerResponse => ({
  id,
  type: 'EXPENSE',
  amount,
  ledgerDate: '2026-12-09',
  categoryId: id,
  categoryName,
  categoryColor: '#3B82F6',
  categoryIcon: 'BUS',
  memo: null,
  paymentMethod: null,
  tags: [],
});

const BUS = ledger(1, '교통', 1450);
const COFFEE = ledger(2, '카페·간식', 4800);

function setup(props: Partial<Parameters<typeof LedgerDayListView>[0]> = {}) {
  const handlers = { onSelect: vi.fn(), onAdd: vi.fn(), onLoadMore: vi.fn() };
  const rendered = render(
    <LedgerDayListView
      date="2026-12-09"
      marks={{ income: 0, expense: 6250, count: 2 }}
      items={[BUS, COFFEE]}
      totalElements={2}
      hasMore={false}
      isLoadingMore={false}
      variant="card"
      {...handlers}
      {...props}
    />,
  );
  return { ...rendered, ...handlers };
}

describe('LedgerDayListView (H6)', () => {
  it('heads the list with the date and weekday', () => {
    setup();

    expect(screen.getByRole('heading', { name: '12월 9일 (수)' })).toBeTruthy();
  });

  it('draws the summary line from the daily-summary day item, not from the listed items', () => {
    // the listed ledgers add up to 6250 won, but the summary line must show the daily-summary values
    setup({ marks: { income: 3200000, expense: 99000, count: 7 } });

    expect(screen.getByText('수입 +3,200,000원 · 지출 -99,000원 · 7건')).toBeTruthy();
  });

  it('shows 0 won when the day has no daily-summary item', () => {
    setup({ marks: { income: 0, expense: 0, count: 0 }, items: [], totalElements: 0 });

    expect(screen.getByText('지출 0원 · 0건')).toBeTruthy();
  });

  it('lists each ledger and reports the chosen one for the edit popup', () => {
    const { onSelect } = setup();

    fireEvent.click(screen.getByRole('button', { name: /카페·간식/ }));

    expect(screen.getByRole('button', { name: /교통/ })).toBeTruthy();
    expect(onSelect).toHaveBeenCalledWith(COFFEE);
  });

  it('opens the create popup from the dashed add card (card variant)', () => {
    const { onAdd } = setup({ variant: 'card' });

    fireEvent.click(screen.getByRole('button', { name: '거래 추가' }));

    expect(onAdd).toHaveBeenCalledTimes(1);
  });

  it('opens the create popup from the header button (row variant)', () => {
    const { onAdd } = setup({ variant: 'row' });

    fireEvent.click(screen.getByRole('button', { name: '거래 추가' }));

    expect(onAdd).toHaveBeenCalledTimes(1);
  });

  it('shows a notice and still offers to add when the day has no ledger', () => {
    const { onAdd } = setup({ items: [], totalElements: 0, marks: { income: 0, expense: 0, count: 0 } });

    expect(screen.getByText('이 날은 거래가 없습니다.')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: '거래 추가' }));
    expect(onAdd).toHaveBeenCalledTimes(1);
  });

  it('does not show the notice or the more button for a day with ledgers on one page', () => {
    setup();

    expect(screen.queryByText('이 날은 거래가 없습니다.')).toBeNull();
    expect(screen.queryByRole('button', { name: '더 보기' })).toBeNull();
  });

  it('shows how many are shown and a more button when the day has over 100 ledgers', () => {
    const { onLoadMore } = setup({ totalElements: 130, hasMore: true });

    expect(screen.getByText('130건 중 2건 표시 중')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: '더 보기' }));
    expect(onLoadMore).toHaveBeenCalledTimes(1);
  });

  it('disables the more button while the next page is loading', () => {
    setup({ totalElements: 130, hasMore: true, isLoadingMore: true });

    expect((screen.getByRole('button', { name: '더 보기' }) as HTMLButtonElement).disabled).toBe(true);
  });
});
