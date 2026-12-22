import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { AxiosError, type AxiosResponse } from 'axios';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { deleteCategory, getLedgerCount } from '../api/category.api';
import type { Category } from '../types/category.types';
import { CategoryDeleteDialogView } from './CategoryDeleteDialog.view';

const refresh = vi.fn();
const onClose = vi.fn();

vi.mock('next/navigation', () => ({ useRouter: () => ({ refresh }) }));
vi.mock('../api/category.api', () => ({
  deleteCategory: vi.fn(),
  getLedgerCount: vi.fn(),
}));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));
// The dialog parts need a Dialog root; the body is tested on its own with plain elements.
vi.mock('@/shared/ui/dialog', () => ({
  DialogTitle: ({ children, className }: { children: React.ReactNode; className?: string }) => (
    <h2 className={className}>{children}</h2>
  ),
  DialogDescription: ({ children, className }: { children: React.ReactNode; className?: string }) => (
    <p className={className}>{children}</p>
  ),
}));

const SHOPPING: Category = { id: 1, type: 'EXPENSE', name: '쇼핑', color: '#EC4899', icon: 'SHOPPING_BAG' };
const FOOD: Category = { id: 2, type: 'EXPENSE', name: '식비', color: '#F97316', icon: 'UTENSILS' };
const CAFE: Category = { id: 4, type: 'EXPENSE', name: '카페', color: '#92400E', icon: 'COFFEE' };

const MOVE_TAB = '거래 30건을 다른 카테고리로 옮기고 삭제';
const DELETE_TAB = '거래 30건도 함께 삭제';
const WARNING = '거래 30건이 영구 삭제되며 되돌릴 수 없습니다. 삭제할까요?';

function failure(status: number, data: object) {
  return new AxiosError('failed', 'ERR_BAD_REQUEST', undefined, undefined, { status, data } as AxiosResponse);
}

async function renderDialog(ledgerCount: number) {
  vi.mocked(getLedgerCount).mockResolvedValue({ ledgerCount });
  render(<CategoryDeleteDialogView category={SHOPPING} candidates={[FOOD, CAFE]} onClose={onClose} />);
  await waitFor(() => expect(getLedgerCount).toHaveBeenCalledWith(1));
}

beforeEach(() => {
  vi.clearAllMocks();
});
afterEach(cleanup);

describe('CategoryDeleteDialogView with no ledgers (X2)', () => {
  it('asks a simple confirmation and sends DELETE without a query', async () => {
    vi.mocked(deleteCategory).mockResolvedValue();
    await renderDialog(0);

    expect(await screen.findByText("'쇼핑' 카테고리를 삭제할까요?")).toBeTruthy();
    expect(screen.queryByRole('tab')).toBeNull();
    expect(deleteCategory).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('button', { name: '삭제' }));

    await waitFor(() => expect(refresh).toHaveBeenCalledTimes(1));
    expect(deleteCategory).toHaveBeenCalledWith(1);
    expect(onClose).toHaveBeenCalled();
  });

  it('does not call DELETE when cancelled', async () => {
    await renderDialog(0);

    fireEvent.click(await screen.findByRole('button', { name: '취소' }));

    expect(deleteCategory).not.toHaveBeenCalled();
    expect(onClose).toHaveBeenCalled();
  });
});

describe('CategoryDeleteDialogView with ledgers (X3, X4)', () => {
  it('shows the title, the count guide and tabs named by the contract choices with move selected', async () => {
    await renderDialog(30);

    expect(await screen.findByText('카테고리 삭제')).toBeTruthy();
    expect(screen.getByText("'쇼핑' 카테고리를 쓰는 거래가 30건 있습니다.")).toBeTruthy();
    const moveTab = screen.getByRole('tab', { name: MOVE_TAB });
    const deleteTab = screen.getByRole('tab', { name: DELETE_TAB });
    expect(moveTab.getAttribute('aria-selected')).toBe('true');
    expect(deleteTab.getAttribute('aria-selected')).toBe('false');
    expect(screen.getByRole('button', { name: '옮기고 삭제' })).toBeTruthy();
  });

  it('lists the other categories of the type as radios with the first one preselected', async () => {
    await renderDialog(30);

    const radios = await screen.findAllByRole('radio');

    expect(radios.map((r) => (r as HTMLInputElement).labels?.[0]?.textContent)).toEqual(['식비', '카페']);
    expect((radios[0] as HTMLInputElement).checked).toBe(true);
    expect((radios[1] as HTMLInputElement).checked).toBe(false);
  });

  it('sends MOVE with the preselected target', async () => {
    vi.mocked(deleteCategory).mockResolvedValue();
    await renderDialog(30);

    fireEvent.click(await screen.findByRole('button', { name: '옮기고 삭제' }));

    await waitFor(() => expect(refresh).toHaveBeenCalledTimes(1));
    expect(deleteCategory).toHaveBeenCalledWith(1, { ledgerAction: 'MOVE', targetCategoryId: 2 });
    expect(onClose).toHaveBeenCalled();
  });

  it('sends MOVE with the chosen target', async () => {
    vi.mocked(deleteCategory).mockResolvedValue();
    await renderDialog(30);

    fireEvent.click(await screen.findByRole('radio', { name: '카페' }));
    fireEvent.click(screen.getByRole('button', { name: '옮기고 삭제' }));

    await waitFor(() => expect(deleteCategory).toHaveBeenCalledWith(1, { ledgerAction: 'MOVE', targetCategoryId: 4 }));
  });

  it('switches tabs with the arrow keys', async () => {
    await renderDialog(30);

    fireEvent.keyDown(await screen.findByRole('tab', { name: MOVE_TAB }), { key: 'ArrowRight' });

    expect(screen.getByRole('tab', { name: DELETE_TAB }).getAttribute('aria-selected')).toBe('true');
  });
});

describe('CategoryDeleteDialogView delete-together flow (X4)', () => {
  async function selectDeleteTab() {
    await renderDialog(30);
    fireEvent.click(await screen.findByRole('tab', { name: DELETE_TAB }));
  }

  it('shows the execute button only, without warning or final button, just by selecting the tab', async () => {
    await selectDeleteTab();

    expect(screen.getByRole('button', { name: '거래 30건과 함께 삭제' })).toBeTruthy();
    expect(screen.queryByText(WARNING)).toBeNull();
    expect(screen.queryByRole('button', { name: '삭제' })).toBeNull();
    expect(screen.queryByRole('radio')).toBeNull();
    expect(deleteCategory).not.toHaveBeenCalled();
  });

  it('shows the warning box with back and delete buttons after the execute button and still does not call DELETE', async () => {
    await selectDeleteTab();

    fireEvent.click(screen.getByRole('button', { name: '거래 30건과 함께 삭제' }));

    expect(screen.getByText(WARNING)).toBeTruthy();
    expect(screen.getByText('거래 30건도 함께 삭제', { selector: 'b, strong' })).toBeTruthy();
    expect(screen.getByRole('button', { name: '돌아가기' })).toBeTruthy();
    expect(screen.getByRole('button', { name: '삭제' })).toBeTruthy();
    expect(deleteCategory).not.toHaveBeenCalled();
  });

  it('goes back to the execute step with the back button', async () => {
    await selectDeleteTab();
    fireEvent.click(screen.getByRole('button', { name: '거래 30건과 함께 삭제' }));

    fireEvent.click(screen.getByRole('button', { name: '돌아가기' }));

    expect(screen.queryByText(WARNING)).toBeNull();
    expect(screen.getByRole('button', { name: '거래 30건과 함께 삭제' })).toBeTruthy();
    expect(deleteCategory).not.toHaveBeenCalled();
  });

  it('sends DELETE with ledgerAction only after the final button', async () => {
    vi.mocked(deleteCategory).mockResolvedValue();
    await selectDeleteTab();
    fireEvent.click(screen.getByRole('button', { name: '거래 30건과 함께 삭제' }));

    fireEvent.click(screen.getByRole('button', { name: '삭제' }));

    await waitFor(() => expect(refresh).toHaveBeenCalledTimes(1));
    expect(deleteCategory).toHaveBeenCalledWith(1, { ledgerAction: 'DELETE' });
    expect(onClose).toHaveBeenCalled();
  });

  it('drops the warning box when switching back to the move tab', async () => {
    await selectDeleteTab();
    fireEvent.click(screen.getByRole('button', { name: '거래 30건과 함께 삭제' }));

    fireEvent.click(screen.getByRole('tab', { name: MOVE_TAB }));
    fireEvent.click(screen.getByRole('tab', { name: DELETE_TAB }));

    expect(screen.queryByText(WARNING)).toBeNull();
  });
});

describe('CategoryDeleteDialogView errors (X5)', () => {
  it('shows the message of 409 CATEGORY_IN_USE, reloads list and count and restarts from the first step', async () => {
    vi.mocked(deleteCategory).mockRejectedValue(
      failure(409, { code: 'CATEGORY_IN_USE', message: '이 카테고리를 쓰는 거래가 있습니다.', details: [] }),
    );
    await renderDialog(30);
    fireEvent.click(await screen.findByRole('tab', { name: DELETE_TAB }));
    fireEvent.click(screen.getByRole('button', { name: '거래 30건과 함께 삭제' }));

    fireEvent.click(screen.getByRole('button', { name: '삭제' }));

    expect((await screen.findByRole('alert')).textContent).toBe('이 카테고리를 쓰는 거래가 있습니다.');
    expect(refresh).toHaveBeenCalledTimes(1);
    await waitFor(() => expect(getLedgerCount).toHaveBeenCalledTimes(2));
    expect(await screen.findByRole('tab', { name: MOVE_TAB })).toBeTruthy();
    expect(screen.getByRole('tab', { name: MOVE_TAB }).getAttribute('aria-selected')).toBe('true');
    expect(screen.queryByText(WARNING)).toBeNull();
    expect(handleRequestError).not.toHaveBeenCalled();
  });

  it('shows the message of 404 CATEGORY_MOVE_TARGET_NOT_FOUND and restarts', async () => {
    vi.mocked(deleteCategory).mockRejectedValue(
      failure(404, { code: 'CATEGORY_MOVE_TARGET_NOT_FOUND', message: '옮길 카테고리를 찾을 수 없습니다.', details: [] }),
    );
    await renderDialog(30);

    fireEvent.click(await screen.findByRole('button', { name: '옮기고 삭제' }));

    expect((await screen.findByRole('alert')).textContent).toBe('옮길 카테고리를 찾을 수 없습니다.');
    expect(refresh).toHaveBeenCalledTimes(1);
    await waitFor(() => expect(getLedgerCount).toHaveBeenCalledTimes(2));
  });

  it('shows the message of 409 CATEGORY_LAST_IN_TYPE and refreshes the list', async () => {
    vi.mocked(deleteCategory).mockRejectedValue(
      failure(409, { code: 'CATEGORY_LAST_IN_TYPE', message: '유형마다 카테고리가 하나 이상 있어야 합니다.', details: [] }),
    );
    await renderDialog(0);

    fireEvent.click(await screen.findByRole('button', { name: '삭제' }));

    expect((await screen.findByRole('alert')).textContent).toBe('유형마다 카테고리가 하나 이상 있어야 합니다.');
    expect(refresh).toHaveBeenCalledTimes(1);
    expect(handleRequestError).not.toHaveBeenCalled();
  });

  it('sends other errors to the common handler', async () => {
    const error = failure(500, { code: 'COMMON_INTERNAL_ERROR', message: 'x', details: [] });
    vi.mocked(deleteCategory).mockRejectedValue(error);
    await renderDialog(0);

    fireEvent.click(await screen.findByRole('button', { name: '삭제' }));

    await waitFor(() => expect(handleRequestError).toHaveBeenCalledWith(error));
    expect(refresh).not.toHaveBeenCalled();
  });
});
