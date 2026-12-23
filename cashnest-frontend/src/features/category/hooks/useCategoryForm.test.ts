import { act, renderHook } from '@testing-library/react';
import { AxiosError, type AxiosResponse } from 'axios';
import type { ChangeEvent, FormEvent } from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { createCategory, updateCategory } from '../api/category.api';
import type { Category } from '../types/category.types';
import { useCategoryForm } from './useCategoryForm';

const refresh = vi.fn();

vi.mock('next/navigation', () => ({ useRouter: () => ({ refresh }) }));
vi.mock('../api/category.api', () => ({
  createCategory: vi.fn(),
  updateCategory: vi.fn(),
  deleteCategory: vi.fn(),
}));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));

const EXISTING: Category = { id: 7, type: 'EXPENSE', name: '식비', color: '#F97316', icon: 'UTENSILS' };

function failure(status: number, data: object) {
  return new AxiosError('failed', 'ERR_BAD_REQUEST', undefined, undefined, { status, data } as AxiosResponse);
}

type Hook = { current: ReturnType<typeof useCategoryForm> };

function type(result: Hook, name: string) {
  act(() => {
    result.current.onChange({ target: { name: 'name', value: name } } as ChangeEvent<HTMLInputElement>);
  });
}

async function submit(result: Hook) {
  await act(async () => {
    result.current.onSubmit({ preventDefault: vi.fn() } as unknown as FormEvent<HTMLFormElement>);
  });
}

describe('useCategoryForm create (F3, F7)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('does not request when validation fails and shows field errors', async () => {
    const onDone = vi.fn();
    const { result } = renderHook(() => useCategoryForm({ type: 'EXPENSE', onDone }));

    await submit(result);

    expect(createCategory).not.toHaveBeenCalled();
    expect(result.current.errors).toEqual({
      name: '카테고리 이름을 입력해주세요.',
      color: '색상을 선택해주세요.',
      icon: '아이콘을 선택해주세요.',
    });
    expect(onDone).not.toHaveBeenCalled();
  });

  it('posts type from the screen, refreshes and closes on success', async () => {
    vi.mocked(createCategory).mockResolvedValue({ ...EXISTING, id: 9, name: '배달', color: '#EF4444', icon: 'PIZZA' });
    const onDone = vi.fn();
    const { result } = renderHook(() => useCategoryForm({ type: 'INCOME', onDone }));
    type(result, ' 배달 ');
    act(() => result.current.onSelectColor('#EF4444'));
    act(() => result.current.onSelectIcon('PIZZA'));

    await submit(result);

    expect(createCategory).toHaveBeenCalledWith({ type: 'INCOME', name: '배달', color: '#EF4444', icon: 'PIZZA' });
    expect(refresh).toHaveBeenCalledTimes(1);
    expect(onDone).toHaveBeenCalledTimes(1);
  });

  it('shows 400 details under the matching fields and does not refresh', async () => {
    vi.mocked(createCategory).mockRejectedValue(
      failure(400, {
        code: 'INVALID_INPUT',
        message: '입력값이 올바르지 않습니다.',
        details: [{ field: 'name', reason: '카테고리 이름은 20자 이하로 입력해주세요.' }],
      }),
    );
    const onDone = vi.fn();
    const { result } = renderHook(() => useCategoryForm({ type: 'EXPENSE', onDone }));
    type(result, '배달');
    act(() => result.current.onSelectColor('#EF4444'));
    act(() => result.current.onSelectIcon('PIZZA'));

    await submit(result);

    expect(result.current.errors.name).toBe('카테고리 이름은 20자 이하로 입력해주세요.');
    expect(refresh).not.toHaveBeenCalled();
    expect(onDone).not.toHaveBeenCalled();
  });

  it('shows a 400 detail of field color under the color field (C5)', async () => {
    vi.mocked(createCategory).mockRejectedValue(
      failure(400, {
        code: 'INVALID_INPUT',
        message: '입력값이 올바르지 않습니다.',
        details: [{ field: 'color', reason: '색상 형식이 올바르지 않습니다.' }],
      }),
    );
    const { result } = renderHook(() => useCategoryForm({ type: 'EXPENSE', onDone: vi.fn() }));
    type(result, '배달');
    act(() => result.current.onSelectColor('#EF4444'));
    act(() => result.current.onSelectIcon('PIZZA'));

    await submit(result);

    expect(result.current.errors.color).toBe('색상 형식이 올바르지 않습니다.');
  });

  it('uppercases a lowercase color from the native picker in state and request (C4)', async () => {
    vi.mocked(createCategory).mockResolvedValue({ ...EXISTING, id: 9 });
    const { result } = renderHook(() => useCategoryForm({ type: 'EXPENSE', onDone: vi.fn() }));
    type(result, '배달');
    act(() => result.current.onSelectColor('#7a3e9d'));
    act(() => result.current.onSelectIcon('PIZZA'));

    expect(result.current.values.color).toBe('#7A3E9D');
    await submit(result);

    expect(createCategory).toHaveBeenCalledWith({ type: 'EXPENSE', name: '배달', color: '#7A3E9D', icon: 'PIZZA' });
  });
});

describe('useCategoryForm edit (F3, F7)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('starts with the category values', () => {
    const { result } = renderHook(() => useCategoryForm({ type: 'EXPENSE', category: EXISTING, onDone: vi.fn() }));

    expect(result.current.values).toEqual({ name: '식비', color: '#F97316', icon: 'UTENSILS' });
  });

  it('puts name, color and icon without type to the category id, then refreshes', async () => {
    vi.mocked(updateCategory).mockResolvedValue({ ...EXISTING, name: '외식', color: '#3B82F6' });
    const onDone = vi.fn();
    const { result } = renderHook(() => useCategoryForm({ type: 'EXPENSE', category: EXISTING, onDone }));
    type(result, '외식');
    act(() => result.current.onSelectColor('#3B82F6'));

    await submit(result);

    expect(updateCategory).toHaveBeenCalledWith(7, { name: '외식', color: '#3B82F6', icon: 'UTENSILS' });
    expect(createCategory).not.toHaveBeenCalled();
    expect(refresh).toHaveBeenCalledTimes(1);
    expect(onDone).toHaveBeenCalledTimes(1);
  });

  it('hands the saved category to onDone so a caller can select the new one (P3)', async () => {
    const created: Category = { ...EXISTING, id: 9, name: '배달', color: '#EF4444', icon: 'PIZZA' };
    vi.mocked(createCategory).mockResolvedValue(created);
    const onDone = vi.fn();
    const { result } = renderHook(() => useCategoryForm({ type: 'EXPENSE', onDone }));
    type(result, '배달');
    act(() => result.current.onSelectColor('#EF4444'));
    act(() => result.current.onSelectIcon('PIZZA'));

    await submit(result);

    expect(onDone).toHaveBeenCalledWith(created);
  });

  it('clears only the changed field error', async () => {
    const { result } = renderHook(() => useCategoryForm({ type: 'EXPENSE', onDone: vi.fn() }));
    await submit(result);

    act(() => result.current.onSelectColor('#EF4444'));

    expect(result.current.errors.color).toBeUndefined();
    expect(result.current.errors.icon).toBe('아이콘을 선택해주세요.');
  });
});
