import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { deleteCategory, getLedgerCount } from '../api/category.api';
import type { Category } from '../types/category.types';
import { CategoryManageView } from './CategoryManage.view';

const refresh = vi.fn();

vi.mock('next/navigation', () => ({ useRouter: () => ({ refresh }) }));
vi.mock('../api/category.api', () => ({
  createCategory: vi.fn(),
  updateCategory: vi.fn(),
  deleteCategory: vi.fn(),
  getLedgerCount: vi.fn(),
}));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));

const SHOPPING: Category = { id: 1, type: 'EXPENSE', name: '쇼핑', color: '#EC4899', icon: 'SHOPPING_BAG' };
const FOOD: Category = { id: 2, type: 'EXPENSE', name: '식비', color: '#F97316', icon: 'UTENSILS' };
const SALARY: Category = { id: 3, type: 'INCOME', name: '월급', color: '#3B82F6', icon: 'WALLET' };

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

describe('CategoryManageView delete flow (X1~X4 entry; details in CategoryDeleteDialog.view.test)', () => {
  function openDelete() {
    render(<CategoryManageView type="EXPENSE" categories={[SHOPPING, FOOD]} />);
    fireEvent.click(screen.getByRole('button', { name: '쇼핑' }));
    fireEvent.click(screen.getByRole('button', { name: '삭제' }));
  }

  it('looks up the ledger count of the category before showing the choices', async () => {
    vi.mocked(getLedgerCount).mockResolvedValue({ ledgerCount: 0 });
    openDelete();

    expect(await screen.findByText("'쇼핑' 카테고리를 삭제할까요?")).toBeTruthy();
    expect(getLedgerCount).toHaveBeenCalledWith(1);
    expect(deleteCategory).not.toHaveBeenCalled();
  });

  it('offers only the other categories of the screen type as move targets', async () => {
    vi.mocked(getLedgerCount).mockResolvedValue({ ledgerCount: 12 });
    openDelete();

    expect(await screen.findByText("'쇼핑' 카테고리를 쓰는 거래가 12건 있습니다.")).toBeTruthy();
    expect(screen.getAllByRole('radio').map((r) => (r as HTMLInputElement).labels?.[0]?.textContent)).toEqual(['식비']);
  });

  it('closes the delete window with cancel without calling DELETE', async () => {
    vi.mocked(getLedgerCount).mockResolvedValue({ ledgerCount: 0 });
    openDelete();

    fireEvent.click(await screen.findByRole('button', { name: '취소' }));

    expect(deleteCategory).not.toHaveBeenCalled();
    expect(screen.queryByText("'쇼핑' 카테고리를 삭제할까요?")).toBeNull();
  });
});
