import { act, renderHook, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { handleRequestError } from '@/shared/api/handleRequestError';
import type { PageResult } from '@/shared/api/types';
import { getLedgerDayPage } from '../api/ledgerDay.api';
import type { LedgerResponse } from '../types/ledger.types';
import { useDayLedgers } from './useDayLedgers';

vi.mock('../api/ledgerDay.api', () => ({ getLedgerDayPage: vi.fn() }));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));

const ledger = (id: number): LedgerResponse => ({
  id,
  type: 'EXPENSE',
  amount: 1000,
  ledgerDate: '2026-12-17',
  categoryId: 1,
  categoryName: '식비',
  categoryColor: '#F97316',
  categoryIcon: 'UTENSILS',
  memo: null,
  paymentMethod: null,
  tags: [],
});

const pageOf = (ids: number[], page: number, totalPages: number, totalElements: number): PageResult<LedgerResponse> => ({
  items: ids.map(ledger),
  page,
  size: 100,
  totalElements,
  totalPages,
});

const ids = (items: LedgerResponse[]) => items.map((item) => item.id);

describe('useDayLedgers (H6)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('starts with the first page and no more button for one page', () => {
    const { result } = renderHook(() =>
      useDayLedgers({ date: '2026-12-17', resetKey: 0, first: pageOf([1, 2], 0, 1, 2) }),
    );

    expect(ids(result.current.items)).toEqual([1, 2]);
    expect(result.current.hasMore).toBe(false);
    expect(result.current.totalElements).toBe(2);
  });

  it('fetches the next page of the same day and appends it', async () => {
    vi.mocked(getLedgerDayPage).mockResolvedValue(pageOf([3, 4], 1, 3, 250));
    const { result } = renderHook(() =>
      useDayLedgers({ date: '2026-12-17', resetKey: 0, first: pageOf([1, 2], 0, 3, 250) }),
    );
    expect(result.current.hasMore).toBe(true);

    await act(async () => {
      await result.current.loadMore();
    });

    expect(getLedgerDayPage).toHaveBeenCalledWith('2026-12-17', 1);
    expect(ids(result.current.items)).toEqual([1, 2, 3, 4]);
    expect(result.current.hasMore).toBe(true);
  });

  it('stops offering more after the last page', async () => {
    vi.mocked(getLedgerDayPage).mockResolvedValueOnce(pageOf([3], 1, 3, 3)).mockResolvedValueOnce(pageOf([4], 2, 3, 4));
    const { result } = renderHook(() =>
      useDayLedgers({ date: '2026-12-17', resetKey: 0, first: pageOf([1, 2], 0, 3, 4) }),
    );

    await act(async () => {
      await result.current.loadMore();
    });
    await act(async () => {
      await result.current.loadMore();
    });

    expect(getLedgerDayPage).toHaveBeenLastCalledWith('2026-12-17', 2);
    expect(ids(result.current.items)).toEqual([1, 2, 3, 4]);
    expect(result.current.hasMore).toBe(false);
  });

  it('drops the extra pages when the selected date changes', async () => {
    vi.mocked(getLedgerDayPage).mockResolvedValue(pageOf([3], 1, 2, 3));
    const { result, rerender } = renderHook((props) => useDayLedgers(props), {
      initialProps: { date: '2026-12-17', resetKey: 0, first: pageOf([1, 2], 0, 2, 3) },
    });
    await act(async () => {
      await result.current.loadMore();
    });
    expect(ids(result.current.items)).toEqual([1, 2, 3]);

    rerender({ date: '2026-12-18', resetKey: 0, first: pageOf([9], 0, 1, 1) });

    expect(ids(result.current.items)).toEqual([9]);
    expect(result.current.hasMore).toBe(false);
  });

  it('drops the extra pages after a save or delete (reset key changes)', async () => {
    vi.mocked(getLedgerDayPage).mockResolvedValue(pageOf([3], 1, 2, 3));
    const { result, rerender } = renderHook((props) => useDayLedgers(props), {
      initialProps: { date: '2026-12-17', resetKey: 0, first: pageOf([1, 2], 0, 2, 3) },
    });
    await act(async () => {
      await result.current.loadMore();
    });

    rerender({ date: '2026-12-17', resetKey: 1, first: pageOf([1, 2], 0, 2, 3) });

    expect(ids(result.current.items)).toEqual([1, 2]);
    expect(result.current.hasMore).toBe(true);
  });

  it('keeps the items and reports through the common error handler when the request fails', async () => {
    const failure = new Error('failed');
    vi.mocked(getLedgerDayPage).mockRejectedValue(failure);
    const { result } = renderHook(() =>
      useDayLedgers({ date: '2026-12-17', resetKey: 0, first: pageOf([1, 2], 0, 2, 150) }),
    );

    await act(async () => {
      await result.current.loadMore();
    });

    await waitFor(() => expect(handleRequestError).toHaveBeenCalledWith(failure));
    expect(ids(result.current.items)).toEqual([1, 2]);
    expect(result.current.hasMore).toBe(true);
  });
});
