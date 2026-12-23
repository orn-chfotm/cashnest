import { act, renderHook, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { getLedgerCount } from '../api/category.api';
import type { Category } from '../types/category.types';
import { useCategoryDelete } from './useCategoryDelete';

vi.mock('next/navigation', () => ({ useRouter: () => ({ refresh: vi.fn() }) }));
vi.mock('../api/category.api', () => ({ deleteCategory: vi.fn(), getLedgerCount: vi.fn() }));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));

const FOOD: Category = { id: 2, type: 'EXPENSE', name: '식비', color: '#F97316', icon: 'UTENSILS' };
const CAFE: Category = { id: 4, type: 'EXPENSE', name: '카페', color: '#92400E', icon: 'COFFEE' };

beforeEach(() => {
  vi.clearAllMocks();
});

describe('useCategoryDelete', () => {
  it('has no count until the request resolves, then holds the response value', async () => {
    vi.mocked(getLedgerCount).mockResolvedValue({ ledgerCount: 7 });

    const { result } = renderHook(() => useCategoryDelete({ categoryId: 1, candidates: [FOOD, CAFE], onDone: vi.fn() }));

    expect(result.current.count).toBeUndefined();
    await waitFor(() => expect(result.current.count).toBe(7));
  });

  it('preselects the first candidate and falls back to it when the chosen one disappears', async () => {
    vi.mocked(getLedgerCount).mockResolvedValue({ ledgerCount: 7 });
    const { result, rerender } = renderHook(
      ({ candidates }) => useCategoryDelete({ categoryId: 1, candidates, onDone: vi.fn() }),
      { initialProps: { candidates: [FOOD, CAFE] } },
    );
    expect(result.current.targetId).toBe(2);

    act(() => result.current.selectTarget(4));
    expect(result.current.targetId).toBe(4);

    rerender({ candidates: [FOOD] });
    expect(result.current.targetId).toBe(2);
  });
});
