import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { AxiosError, type AxiosResponse } from 'axios';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { deleteCategory } from '../api/category.api';
import type { Category } from '../types/category.types';
import { CategoryManageView } from './CategoryManage.view';

const refresh = vi.fn();

vi.mock('next/navigation', () => ({ useRouter: () => ({ refresh }) }));
vi.mock('../api/category.api', () => ({
  createCategory: vi.fn(),
  updateCategory: vi.fn(),
  deleteCategory: vi.fn(),
}));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));

const SHOPPING: Category = { id: 1, type: 'EXPENSE', name: '쇼핑', color: '#EC4899', icon: 'SHOPPING_BAG' };
const FOOD: Category = { id: 2, type: 'EXPENSE', name: '식비', color: '#F97316', icon: 'UTENSILS' };
const SALARY: Category = { id: 3, type: 'INCOME', name: '월급', color: '#3B82F6', icon: 'WALLET' };

function failure(status: number, data: object) {
  return new AxiosError('failed', 'ERR_BAD_REQUEST', undefined, undefined, { status, data } as AxiosResponse);
}

beforeEach(() => {
  vi.clearAllMocks();
});
afterEach(cleanup);

describe('CategoryManageView list (F2)', () => {
  it('shows same-named categories as separate tiles in response order', () => {
    const twin = { ...FOOD, id: 5 };
    render(<CategoryManageView type="EXPENSE" categories={[FOOD, twin, SHOPPING]} />);

    const names = screen.getAllByRole('button', { name: /^(식비|쇼핑)$/ }).map((b) => b.textContent);

    expect(names).toEqual(['식비', '식비', '쇼핑']);
  });

  it('does not show HEX text or icon color explanation in the list for an off-palette color (C11, C12)', () => {
    const custom = { ...FOOD, id: 9, color: '#7A3E9D' };
    const { container } = render(<CategoryManageView type="EXPENSE" categories={[custom, SHOPPING]} />);

    expect(container.textContent).not.toMatch(/#[0-9A-Fa-f]{3,6}/);
    expect(screen.queryByText(/#7A3E9D/i)).toBeNull();
    expect(container.textContent).not.toMatch(/아이콘\s*색|대비/);
  });

  it('shows the screen type in the title', () => {
    render(<CategoryManageView type="INCOME" categories={[SALARY]} />);

    expect(screen.getByRole('heading', { name: '수입 카테고리' })).toBeTruthy();
  });

  it('has a single heading for the expense screen', () => {
    render(<CategoryManageView type="EXPENSE" categories={[FOOD]} />);

    expect(screen.getAllByRole('heading', { name: '지출 카테고리' })).toHaveLength(1);
  });

  it('links back to /settings with an accessible name', () => {
    render(<CategoryManageView type="INCOME" categories={[SALARY]} />);

    expect(screen.getByRole('link', { name: '설정으로 돌아가기' }).getAttribute('href')).toBe('/settings');
  });

  it('shows a breadcrumb with a settings link and the current page', () => {
    render(<CategoryManageView type="INCOME" categories={[SALARY]} />);

    const nav = screen.getByRole('navigation', { name: '경로' });
    expect(within(nav).getByRole('link', { name: '설정' }).getAttribute('href')).toBe('/settings');
    const current = nav.querySelector('[aria-current="page"]');
    expect(current?.textContent).toBe('수입 카테고리');
  });
});

describe('CategoryManageView delete button (F5)', () => {
  it('disables delete with the guide linked by aria-describedby when only one remains', () => {
    render(<CategoryManageView type="INCOME" categories={[SALARY]} />);

    fireEvent.click(screen.getByRole('button', { name: '월급' }));

    const button = screen.getByRole('button', { name: '삭제' }) as HTMLButtonElement;
    expect(button.disabled).toBe(true);
    const guide = document.getElementById(button.getAttribute('aria-describedby') ?? '');
    expect(guide?.textContent).toContain('유형마다 카테고리가 하나 이상 있어야 합니다.');
  });

  it('enables delete when two or more exist', () => {
    render(<CategoryManageView type="EXPENSE" categories={[SHOPPING, FOOD]} />);

    fireEvent.click(screen.getByRole('button', { name: '쇼핑' }));

    expect((screen.getByRole('button', { name: '삭제' }) as HTMLButtonElement).disabled).toBe(false);
    expect(screen.queryByText('유형마다 카테고리가 하나 이상 있어야 합니다.')).toBeNull();
  });
});

describe('CategoryManageView delete flow (F6, F7)', () => {
  function openDeleteConfirm() {
    render(<CategoryManageView type="EXPENSE" categories={[SHOPPING, FOOD]} />);
    fireEvent.click(screen.getByRole('button', { name: '쇼핑' }));
    fireEvent.click(screen.getByRole('button', { name: '삭제' }));
  }

  it('asks for confirmation and does not call DELETE before confirming', () => {
    openDeleteConfirm();

    expect(screen.getByText("'쇼핑' 카테고리를 삭제할까요?")).toBeTruthy();
    expect(deleteCategory).not.toHaveBeenCalled();
  });

  it('does not call DELETE when cancelled', () => {
    openDeleteConfirm();

    fireEvent.click(screen.getByRole('button', { name: '취소' }));

    expect(deleteCategory).not.toHaveBeenCalled();
    expect(screen.queryByText("'쇼핑' 카테고리를 삭제할까요?")).toBeNull();
  });

  it('calls DELETE with the id and refreshes after confirming', async () => {
    vi.mocked(deleteCategory).mockResolvedValue();
    openDeleteConfirm();

    fireEvent.click(screen.getByRole('button', { name: '삭제' }));

    await waitFor(() => expect(refresh).toHaveBeenCalledTimes(1));
    expect(deleteCategory).toHaveBeenCalledWith(1);
    expect(screen.queryByText("'쇼핑' 카테고리를 삭제할까요?")).toBeNull();
  });

  it('shows the BE message of 409 CATEGORY_LAST_IN_TYPE and refreshes the list', async () => {
    vi.mocked(deleteCategory).mockRejectedValue(
      failure(409, { code: 'CATEGORY_LAST_IN_TYPE', message: '유형마다 카테고리가 하나 이상 있어야 합니다.', details: [] }),
    );
    openDeleteConfirm();

    fireEvent.click(screen.getByRole('button', { name: '삭제' }));

    expect((await screen.findByRole('alert')).textContent).toBe('유형마다 카테고리가 하나 이상 있어야 합니다.');
    expect(refresh).toHaveBeenCalledTimes(1);
    expect(handleRequestError).not.toHaveBeenCalled();
  });

  it('shows the BE message of 409 CATEGORY_IN_USE', async () => {
    vi.mocked(deleteCategory).mockRejectedValue(
      failure(409, {
        code: 'CATEGORY_IN_USE',
        message: '이 카테고리를 쓰는 거래가 있습니다. 거래를 옮기거나 함께 삭제해주세요.',
        details: [],
      }),
    );
    openDeleteConfirm();

    fireEvent.click(screen.getByRole('button', { name: '삭제' }));

    expect((await screen.findByRole('alert')).textContent).toBe(
      '이 카테고리를 쓰는 거래가 있습니다. 거래를 옮기거나 함께 삭제해주세요.',
    );
  });

  it('sends other errors to the common handler', async () => {
    const error = failure(500, { code: 'COMMON_INTERNAL_ERROR', message: 'x', details: [] });
    vi.mocked(deleteCategory).mockRejectedValue(error);
    openDeleteConfirm();

    fireEvent.click(screen.getByRole('button', { name: '삭제' }));

    await waitFor(() => expect(handleRequestError).toHaveBeenCalledWith(error));
    expect(refresh).not.toHaveBeenCalled();
  });
});
