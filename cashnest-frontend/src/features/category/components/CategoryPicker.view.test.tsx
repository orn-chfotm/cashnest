import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { createCategory, listCategories } from '../api/category.api';
import type { Category } from '../types/category.types';
import { CategoryPickerView } from './CategoryPicker.view';

const refresh = vi.fn();

vi.mock('next/navigation', () => ({ useRouter: () => ({ refresh }) }));
vi.mock('../api/category.api', () => ({
  listCategories: vi.fn(),
  createCategory: vi.fn(),
  updateCategory: vi.fn(),
  deleteCategory: vi.fn(),
}));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));

const FOOD: Category = { id: 1, type: 'EXPENSE', name: '식비', color: '#F97316', icon: 'UTENSILS' };
const BUS: Category = { id: 2, type: 'EXPENSE', name: '교통', color: '#3B82F6', icon: 'BUS' };
const SALARY: Category = { id: 3, type: 'INCOME', name: '월급', color: '#22C55E', icon: 'WALLET' };

function setup(props: Partial<Parameters<typeof CategoryPickerView>[0]> = {}) {
  const onSelect = vi.fn();
  const onClose = vi.fn();
  render(<CategoryPickerView type="EXPENSE" selectedId={1} onSelect={onSelect} onClose={onClose} {...props} />);
  return { onSelect, onClose };
}

beforeEach(() => {
  vi.mocked(listCategories).mockResolvedValue([FOOD, BUS]);
});
afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('CategoryPickerView list (P1, P2)', () => {
  it('loads the categories of the tab type when it opens', async () => {
    setup();

    await screen.findByRole('radio', { name: '식비' });

    expect(listCategories).toHaveBeenCalledTimes(1);
    expect(listCategories).toHaveBeenCalledWith('EXPENSE');
  });

  it('loads the income categories for an income tab', async () => {
    vi.mocked(listCategories).mockResolvedValue([SALARY]);
    setup({ type: 'INCOME', selectedId: null });

    await screen.findByRole('radio', { name: '월급' });

    expect(listCategories).toHaveBeenCalledWith('INCOME');
  });

  it('shows a heading and the rows in response order with the current one checked', async () => {
    setup({ selectedId: 2 });

    const rows = await screen.findAllByRole('radio');

    expect(screen.getByRole('heading', { name: '카테고리 선택' })).toBeTruthy();
    expect(rows.map((row) => row.textContent)).toEqual(['식비', '교통']);
    expect(rows.map((row) => row.getAttribute('aria-checked'))).toEqual(['false', 'true']);
    expect(screen.getByRole('radiogroup', { name: '카테고리' })).toBeTruthy();
  });

  it('returns the chosen category through onSelect', async () => {
    const { onSelect } = setup();

    fireEvent.click(await screen.findByRole('radio', { name: '교통' }));

    expect(onSelect).toHaveBeenCalledTimes(1);
    expect(onSelect).toHaveBeenCalledWith(BUS);
  });

  it('moves focus between rows with the arrow keys without choosing', async () => {
    const { onSelect } = setup();
    const food = await screen.findByRole('radio', { name: '식비' });
    food.focus();

    fireEvent.keyDown(food, { key: 'ArrowDown' });

    expect(document.activeElement).toBe(screen.getByRole('radio', { name: '교통' }));
    expect(onSelect).not.toHaveBeenCalled();
  });

  it('puts the heading in focus when it opens so keyboard users start at the new step', async () => {
    setup();

    await screen.findByRole('radio', { name: '식비' });

    expect(document.activeElement).toBe(screen.getByRole('heading', { name: '카테고리 선택' }));
  });

  it('goes back without choosing with the back button', async () => {
    const { onClose, onSelect } = setup();
    await screen.findByRole('radio', { name: '식비' });

    fireEvent.click(screen.getByRole('button', { name: '폼으로 돌아가기' }));

    expect(onClose).toHaveBeenCalledTimes(1);
    expect(onSelect).not.toHaveBeenCalled();
  });

  it('has no edit or delete entry (P4)', async () => {
    setup();
    await screen.findByRole('radio', { name: '식비' });

    expect(screen.queryByRole('button', { name: /수정|삭제/ })).toBeNull();
  });

  it('shows the skeleton while the first response is pending, keeping the heading and register button', () => {
    vi.mocked(listCategories).mockReturnValue(new Promise(() => {}));
    setup();

    expect(screen.getByRole('status').getAttribute('aria-busy')).toBe('true');
    expect(screen.getAllByText('불러오는 중입니다.')).toHaveLength(1);
    expect(screen.queryByText('불러오는 중…')).toBeNull();
    expect(screen.queryByRole('radio')).toBeNull();
    expect(screen.getByRole('heading', { name: '카테고리 선택' })).toBeTruthy();
    expect(screen.getByRole('button', { name: '＋ 새 카테고리 등록' })).toBeTruthy();
  });

  it('replaces the skeleton with the rows once the response arrives', async () => {
    setup();

    await screen.findByRole('radio', { name: '식비' });

    expect(screen.queryByRole('status')).toBeNull();
  });

  it('shows no skeleton for an empty list or a failed lookup', async () => {
    vi.mocked(listCategories).mockResolvedValue([]);
    setup({ selectedId: null });

    await screen.findByText('이 유형의 카테고리가 없습니다. 아래에서 새로 등록해주세요.');

    expect(screen.queryByRole('status')).toBeNull();
    cleanup();

    // 조회 실패 뒤 재시도 버튼이 나온 상태에서도 스켈레톤이 없어야 한다.
    vi.mocked(listCategories).mockRejectedValueOnce(new Error('network'));
    setup();

    await screen.findByRole('button', { name: '다시 불러오기' });

    expect(screen.queryByRole('status')).toBeNull();
  });

  it('guides to register one when the type has no category', async () => {
    vi.mocked(listCategories).mockResolvedValue([]);
    setup({ selectedId: null });

    expect(await screen.findByText('이 유형의 카테고리가 없습니다. 아래에서 새로 등록해주세요.')).toBeTruthy();
    expect(screen.getByRole('button', { name: '＋ 새 카테고리 등록' })).toBeTruthy();
  });

  it('hands a failed lookup to the common handler and offers a retry', async () => {
    const error = new Error('network');
    vi.mocked(listCategories).mockRejectedValueOnce(error);
    setup();

    await waitFor(() => expect(handleRequestError).toHaveBeenCalledWith(error));
    fireEvent.click(await screen.findByRole('button', { name: '다시 불러오기' }));

    expect(await screen.findByRole('radio', { name: '식비' })).toBeTruthy();
    expect(listCategories).toHaveBeenCalledTimes(2);
  });
});

describe('CategoryPickerView register (P3, F9)', () => {
  it('opens the category editor as a dialog for the tab type', async () => {
    setup();
    await screen.findByRole('radio', { name: '식비' });

    fireEvent.click(screen.getByRole('button', { name: '＋ 새 카테고리 등록' }));

    expect(screen.getByRole('dialog', { name: '새 지출 카테고리' })).toBeTruthy();
    expect(screen.getByLabelText('카테고리 이름')).toBeTruthy();
  });

  it('uses the income title for an income tab', async () => {
    vi.mocked(listCategories).mockResolvedValue([SALARY]);
    setup({ type: 'INCOME', selectedId: 3 });
    await screen.findByRole('radio', { name: '월급' });

    fireEvent.click(screen.getByRole('button', { name: '＋ 새 카테고리 등록' }));

    expect(screen.getByRole('dialog', { name: '새 수입 카테고리' })).toBeTruthy();
  });

  it('posts the new category with the tab type and returns it through onSelect', async () => {
    const created: Category = { id: 9, type: 'EXPENSE', name: '배달', color: '#EF4444', icon: 'UTENSILS' };
    vi.mocked(createCategory).mockResolvedValue(created);
    const { onSelect } = setup();
    await screen.findByRole('radio', { name: '식비' });
    fireEvent.click(screen.getByRole('button', { name: '＋ 새 카테고리 등록' }));

    fireEvent.change(screen.getByLabelText('카테고리 이름'), { target: { value: '배달' } });
    fireEvent.click(screen.getAllByRole('button', { name: /^색상 / })[0]);
    fireEvent.click(screen.getByRole('button', { name: '아이콘 UTENSILS' }));
    fireEvent.click(screen.getByRole('button', { name: '저장' }));

    await waitFor(() => expect(onSelect).toHaveBeenCalledWith(created));
    expect(createCategory).toHaveBeenCalledWith({ type: 'EXPENSE', name: '배달', color: '#EF4444', icon: 'UTENSILS' });
    await waitFor(() => expect(screen.queryByLabelText('카테고리 이름')).toBeNull());
  });

  it('closes the editor with cancel without choosing anything', async () => {
    const { onSelect } = setup();
    await screen.findByRole('radio', { name: '식비' });
    fireEvent.click(screen.getByRole('button', { name: '＋ 새 카테고리 등록' }));

    fireEvent.click(screen.getByRole('button', { name: '취소' }));

    await waitFor(() => expect(screen.queryByLabelText('카테고리 이름')).toBeNull());
    expect(onSelect).not.toHaveBeenCalled();
  });
});
