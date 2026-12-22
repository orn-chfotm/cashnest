import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { AxiosError, type AxiosResponse } from 'axios';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { notify } from '@/shared/lib/notify';
import { createLedger, deleteLedger, updateLedger } from '../api/ledger.api';
import { searchTags } from '../api/tag.api';
import type { CategoryOption, LedgerResponse } from '../types/ledger.types';
import { LedgerFormDialogView, type LedgerFormDialogProps } from './LedgerFormDialog.view';

const refresh = vi.fn();
// created by vi.hoisted so this test does not import the category module (structure rule 3, P5): it only replaces its API
const listCategories = vi.hoisted(() => vi.fn());

vi.mock('next/navigation', () => ({ useRouter: () => ({ refresh }) }));
vi.mock('../api/ledger.api', () => ({ createLedger: vi.fn(), updateLedger: vi.fn(), deleteLedger: vi.fn() }));
vi.mock('../api/tag.api', () => ({ searchTags: vi.fn() }));
vi.mock('@/features/category/api/category.api', () => ({
  listCategories,
  createCategory: vi.fn(),
  updateCategory: vi.fn(),
  deleteCategory: vi.fn(),
}));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));
vi.mock('@/shared/lib/notify', () => ({ notify: vi.fn() }));

const FOOD: CategoryOption = { id: 1, type: 'EXPENSE', name: '식비', color: '#F97316', icon: 'UTENSILS' };
const BUS: CategoryOption = { id: 2, type: 'EXPENSE', name: '교통', color: '#3B82F6', icon: 'BUS' };
const SALARY: CategoryOption = { id: 3, type: 'INCOME', name: '월급', color: '#22C55E', icon: 'WALLET' };
const CATEGORIES = [FOOD, BUS, SALARY];
const TODAY = '2026-12-17';

const EXISTING: LedgerResponse = {
  id: 10,
  type: 'EXPENSE',
  amount: 12000,
  ledgerDate: '2026-12-01',
  categoryId: 2,
  categoryName: '교통',
  categoryColor: '#3B82F6',
  categoryIcon: 'BUS',
  memo: '출근',
  paymentMethod: '카드',
  tags: [
    { id: 3, name: '점심' },
    { id: 7, name: '회사' },
  ],
};
const SAVED: LedgerResponse = { ...EXISTING, id: 11, amount: 5000 };

function failure(status: number, data: object) {
  return new AxiosError('failed', 'ERR_BAD_REQUEST', undefined, undefined, { status, data } as AxiosResponse);
}

function setup(props: Partial<LedgerFormDialogProps> = {}) {
  const onOpenChange = vi.fn();
  const onSaved = vi.fn();
  const onDeleted = vi.fn();
  const base = { open: true, onOpenChange, onSaved, onDeleted, categories: CATEGORIES, today: TODAY };
  const element =
    props.mode === 'edit' ? (
      <LedgerFormDialogView {...base} mode="edit" ledger={EXISTING} {...props} />
    ) : (
      <LedgerFormDialogView {...base} mode="create" initialDate="2026-12-09" {...(props as object)} />
    );
  const rendered = render(element);
  return { ...rendered, onOpenChange, onSaved, onDeleted };
}

const amountInput = () => screen.getByLabelText('금액') as HTMLInputElement;
const dateInput = () => screen.getByLabelText('거래일') as HTMLInputElement;
const memoInput = () => screen.getByLabelText(/^메모/) as HTMLInputElement;
const paymentInput = () => screen.getByLabelText(/^결제수단/) as HTMLInputElement;
const categoryButton = () => screen.getByRole('button', { name: /변경/ });
const escape = () => fireEvent.keyDown(document.activeElement ?? document.body, { key: 'Escape', code: 'Escape' });

function typeAmount(value: string) {
  fireEvent.change(amountInput(), { target: { value } });
}

function submit() {
  fireEvent.click(screen.getByRole('button', { name: '저장' }));
}

beforeEach(() => {
  vi.mocked(searchTags).mockResolvedValue([]);
  listCategories.mockResolvedValue([FOOD, BUS]);
});
afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('LedgerFormDialogView create (F1, F2, F5, F10)', () => {
  it('renders nothing while closed', () => {
    setup({ open: false });

    expect(screen.queryByRole('dialog')).toBeNull();
  });

  it('opens as a dialog titled 거래 등록 with the expense type and its first category selected', () => {
    setup();

    expect(screen.getByRole('dialog', { name: '거래 등록' })).toBeTruthy();
    expect(screen.getByRole('radio', { name: '지출' }).getAttribute('aria-checked')).toBe('true');
    expect(categoryButton().textContent).toContain('식비');
  });

  it('fills the ledger date with the date the caller gave and marks it as the selected date (Q8)', () => {
    setup({ initialDate: '2026-12-09' } as Partial<LedgerFormDialogProps>);

    expect(dateInput().value).toBe('2026-12-09');
    expect(screen.getByText('선택한 날짜')).toBeTruthy();
  });

  it('falls back to today without the selected date label when the caller gave no date', () => {
    setup({ initialDate: null } as Partial<LedgerFormDialogProps>);

    expect(dateInput().value).toBe(TODAY);
    expect(screen.queryByText('선택한 날짜')).toBeNull();
  });

  it('switches to the first category of the other type with the toggle', () => {
    setup();

    fireEvent.click(screen.getByRole('radio', { name: '수입' }));

    expect(screen.getByRole('radio', { name: '수입' }).getAttribute('aria-checked')).toBe('true');
    expect(categoryButton().textContent).toContain('월급');
  });

  it('shows the amount sign only as a display: - for an expense and + for an income', () => {
    setup();
    expect(screen.getByTestId('amount-sign').textContent).toBe('-');

    fireEvent.click(screen.getByRole('radio', { name: '수입' }));

    expect(screen.getByTestId('amount-sign').textContent).toBe('+');
  });

  it('guides to register a category when the type has none and asks for one on submit (F3)', () => {
    setup({ categories: [FOOD, BUS] } as Partial<LedgerFormDialogProps>);

    fireEvent.click(screen.getByRole('radio', { name: '수입' }));

    expect(screen.getByText('이 유형의 카테고리가 없습니다. 카테고리 선택에서 새로 등록해주세요.')).toBeTruthy();
    typeAmount('1000');
    submit();
    expect(screen.getByText('카테고리를 선택해주세요.')).toBeTruthy();
    expect(createLedger).not.toHaveBeenCalled();
  });

  it('has the memo, payment method and tag inputs of the extra info column', () => {
    setup();

    expect(memoInput()).toBeTruthy();
    expect(paymentInput().getAttribute('placeholder')).toBe('예: 카드, 현금');
    expect(screen.getByRole('combobox', { name: /태그/ })).toBeTruthy();
    expect(screen.getByText('0/200')).toBeTruthy();
  });

  it('counts memo characters', () => {
    setup();

    fireEvent.change(memoInput(), { target: { value: '점심값' } });

    expect(screen.getByText('3/200')).toBeTruthy();
  });
});

describe('LedgerFormDialogView mobile extra info (F10, R28)', () => {
  it('has a collapsible 추가 정보 header that carries the expanded state', () => {
    setup();

    const header = screen.getByRole('button', { name: /추가 정보/ });
    expect(header.textContent).toContain('메모 · 결제수단 · 태그');
    expect(header.getAttribute('aria-expanded')).toBe('false');

    fireEvent.click(header);

    expect(header.getAttribute('aria-expanded')).toBe('true');
    const region = document.getElementById(header.getAttribute('aria-controls') ?? '');
    expect(region?.contains(memoInput())).toBe(true);
  });

  it('expands the collapsed area when a server error is on one of its fields', async () => {
    vi.mocked(createLedger).mockRejectedValue(
      failure(400, {
        code: 'INVALID_INPUT',
        message: 'x',
        details: [{ field: 'memo', reason: '메모는 200자 이하로 입력해주세요.' }],
      }),
    );
    setup();
    typeAmount('1000');

    submit();

    expect(await screen.findByText('메모는 200자 이하로 입력해주세요.')).toBeTruthy();
    expect(screen.getByRole('button', { name: /추가 정보/ }).getAttribute('aria-expanded')).toBe('true');
  });
});

describe('LedgerFormDialogView validation literals (L2, F5)', () => {
  it.each([
    ['', '금액을 입력해주세요.'],
    ['0', '금액은 0원보다 커야 합니다.'],
    ['12000.5', '금액은 원 단위 정수로 입력해주세요.'],
    ['10000000001', '금액은 100억 원 이하로 입력해주세요.'],
  ])('amount %j shows %s and sends nothing', (amount, message) => {
    setup();
    typeAmount(amount);

    submit();

    expect(screen.getByText(message)).toBeTruthy();
    expect(createLedger).not.toHaveBeenCalled();
  });

  it('shows the date, memo and payment method messages', () => {
    setup();
    typeAmount('1000');
    fireEvent.change(dateInput(), { target: { value: '1999-12-31' } });
    fireEvent.change(memoInput(), { target: { value: 'a'.repeat(201) } });
    fireEvent.change(paymentInput(), { target: { value: 'b'.repeat(31) } });

    submit();

    expect(screen.getByText('거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다.')).toBeTruthy();
    expect(screen.getByText('메모는 200자 이하로 입력해주세요.')).toBeTruthy();
    expect(screen.getByText('결제수단은 30자 이하로 입력해주세요.')).toBeTruthy();
  });

  it('asks for the date when it is empty', () => {
    setup();
    typeAmount('1000');
    fireEvent.change(dateInput(), { target: { value: '' } });

    submit();

    expect(screen.getByText('거래일을 입력해주세요.')).toBeTruthy();
  });
});

describe('LedgerFormDialogView save (F6, F7)', () => {
  it('posts the request, refreshes, hands the saved ledger to onSaved and closes', async () => {
    vi.mocked(createLedger).mockResolvedValue(SAVED);
    const { onSaved, onOpenChange } = setup();
    typeAmount('5000');
    fireEvent.change(paymentInput(), { target: { value: ' 현금 ' } });

    submit();

    await waitFor(() => expect(onSaved).toHaveBeenCalledWith(SAVED));
    expect(createLedger).toHaveBeenCalledWith({
      type: 'EXPENSE',
      categoryId: 1,
      amount: 5000,
      ledgerDate: '2026-12-09',
      memo: null,
      paymentMethod: '현금',
      tags: [],
    });
    expect(refresh).toHaveBeenCalled();
    expect(onOpenChange).toHaveBeenCalledWith(false);
  });

  it('shows BE field messages under the input, ledgerDateInRange included', async () => {
    vi.mocked(createLedger).mockRejectedValue(
      failure(400, {
        code: 'INVALID_INPUT',
        message: 'x',
        details: [{ field: 'ledgerDateInRange', reason: '거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다.' }],
      }),
    );
    const { onOpenChange } = setup();
    typeAmount('1000');

    submit();

    expect(await screen.findByText('거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다.')).toBeTruthy();
    expect(onOpenChange).not.toHaveBeenCalled();
  });

  it('shows the BE message, clears the category and reloads when the category is gone (404 CATEGORY_NOT_FOUND)', async () => {
    vi.mocked(createLedger).mockRejectedValue(
      failure(404, { code: 'CATEGORY_NOT_FOUND', message: '카테고리를 찾을 수 없습니다.', details: [] }),
    );
    setup();
    typeAmount('1000');

    submit();

    expect(await screen.findByText('카테고리를 찾을 수 없습니다.')).toBeTruthy();
    expect(categoryButton().textContent).not.toContain('식비');
    expect(refresh).toHaveBeenCalled();
  });

  it('closes after a notice when the edited ledger is already gone (404 LEDGER_NOT_FOUND)', async () => {
    vi.mocked(updateLedger).mockRejectedValue(
      failure(404, { code: 'LEDGER_NOT_FOUND', message: '거래를 찾을 수 없습니다.', details: [] }),
    );
    const { onOpenChange, onSaved } = setup({ mode: 'edit', ledger: EXISTING } as Partial<LedgerFormDialogProps>);

    submit();

    await waitFor(() => expect(onOpenChange).toHaveBeenCalledWith(false));
    expect(notify).toHaveBeenCalledWith('거래를 찾을 수 없습니다.');
    expect(onSaved).not.toHaveBeenCalled();
  });
});

describe('LedgerFormDialogView category step (F8, F9, P2)', () => {
  async function openPicker() {
    fireEvent.click(categoryButton());
    return screen.findByRole('radio', { name: '교통' });
  }

  it('replaces the form with the category picker, in the same dialog', async () => {
    setup();

    await openPicker();

    expect(screen.getByRole('heading', { name: '카테고리 선택' })).toBeTruthy();
    expect(screen.getByRole('dialog')).toBeTruthy();
    expect(screen.queryByLabelText('금액')).toBeNull();
    expect(listCategories).toHaveBeenCalledWith('EXPENSE');
  });

  it('keeps amount, date, memo, payment method and tags across a round trip to the step', async () => {
    setup();
    typeAmount('7000');
    fireEvent.change(dateInput(), { target: { value: '2026-12-20' } });
    fireEvent.change(memoInput(), { target: { value: '점심값' } });
    fireEvent.change(paymentInput(), { target: { value: '카드' } });
    const tagInput = screen.getByRole('combobox', { name: /태그/ });
    fireEvent.change(tagInput, { target: { value: '회식' } });
    fireEvent.click(await screen.findByRole('option', { name: /새로 만들기/ }));
    await openPicker();

    fireEvent.click(screen.getByRole('button', { name: '폼으로 돌아가기' }));

    expect(amountInput().value).toBe('7000');
    expect(dateInput().value).toBe('2026-12-20');
    expect(memoInput().value).toBe('점심값');
    expect(paymentInput().value).toBe('카드');
    expect(screen.getByText('#회식')).toBeTruthy();
    expect(categoryButton().textContent).toContain('식비');
  });

  it('shows the chosen category in the form after the step and keeps the other values', async () => {
    setup();
    typeAmount('7000');
    await openPicker();

    fireEvent.click(screen.getByRole('radio', { name: '교통' }));

    expect(screen.getByRole('dialog', { name: '거래 등록' })).toBeTruthy();
    expect(categoryButton().textContent).toContain('교통');
    expect(amountInput().value).toBe('7000');
  });

  it('moves focus to the step heading and back to the category row (R30)', async () => {
    setup();
    // the dialog's own initial focus (the amount input) settles asynchronously: wait, like a user would
    await waitFor(() => expect(document.activeElement).toBe(amountInput()));

    await openPicker();
    expect(document.activeElement).toBe(screen.getByRole('heading', { name: '카테고리 선택' }));

    fireEvent.click(screen.getByRole('button', { name: '폼으로 돌아가기' }));

    expect(document.activeElement).toBe(categoryButton());
  });

  it('goes back to the form with Esc in the step and does not close the popup', async () => {
    const { onOpenChange } = setup();
    await openPicker();

    escape();

    await waitFor(() => expect(screen.getByLabelText('금액')).toBeTruthy());
    expect(onOpenChange).not.toHaveBeenCalled();
  });

  it('closes only the nested editor with Esc and keeps the step and the popup (F9)', async () => {
    const { onOpenChange } = setup();
    await openPicker();
    fireEvent.click(screen.getByRole('button', { name: '＋ 새 카테고리 등록' }));
    expect(screen.getByRole('dialog', { name: '새 지출 카테고리' })).toBeTruthy();

    escape();

    await waitFor(() => expect(screen.queryByRole('dialog', { name: '새 지출 카테고리' })).toBeNull());
    expect(screen.getByRole('heading', { name: '카테고리 선택' })).toBeTruthy();
    expect(onOpenChange).not.toHaveBeenCalled();
  });
});

describe('LedgerFormDialogView close confirm (F11, Q12, Q15)', () => {
  it('closes at once with Esc when nothing changed', () => {
    const { onOpenChange } = setup();

    escape();

    expect(onOpenChange).toHaveBeenCalledWith(false);
  });

  it('closes at once with 취소 when nothing changed', () => {
    const { onOpenChange } = setup();

    fireEvent.click(screen.getByRole('button', { name: '취소' }));

    expect(onOpenChange).toHaveBeenCalledWith(false);
  });

  it('asks inline with the fixed text and buttons when a value changed, instead of closing', () => {
    const { onOpenChange } = setup();
    typeAmount('100');

    escape();

    expect(screen.getByText('입력한 내용이 사라집니다. 닫을까요?')).toBeTruthy();
    expect(screen.getByRole('button', { name: '계속 입력' })).toBeTruthy();
    expect(screen.getByRole('button', { name: '닫기' })).toBeTruthy();
    expect(onOpenChange).not.toHaveBeenCalled();
    expect(screen.getAllByRole('dialog')).toHaveLength(1); // no new modal over the popup
  });

  it('asks with 취소 and with the close button too', () => {
    const { onOpenChange } = setup();
    typeAmount('100');

    fireEvent.click(screen.getByRole('button', { name: '취소' }));
    expect(screen.getByText('입력한 내용이 사라집니다. 닫을까요?')).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: '계속 입력' }));

    fireEvent.click(screen.getByRole('button', { name: '팝업 닫기' }));
    expect(screen.getByText('입력한 내용이 사라집니다. 닫을까요?')).toBeTruthy();
    expect(onOpenChange).not.toHaveBeenCalled();
  });

  it('keeps the values with 계속 입력 and closes with 닫기', () => {
    const { onOpenChange } = setup();
    typeAmount('100');
    escape();

    fireEvent.click(screen.getByRole('button', { name: '계속 입력' }));

    expect(screen.queryByText('입력한 내용이 사라집니다. 닫을까요?')).toBeNull();
    expect(amountInput().value).toBe('100');
    expect(onOpenChange).not.toHaveBeenCalled();

    escape();
    fireEvent.click(screen.getByRole('button', { name: '닫기' }));

    expect(onOpenChange).toHaveBeenCalledWith(false);
  });

  it('treats Esc on the confirm line as 계속 입력', () => {
    const { onOpenChange } = setup();
    typeAmount('100');
    escape();

    escape();

    expect(screen.queryByText('입력한 내용이 사라집니다. 닫을까요?')).toBeNull();
    expect(onOpenChange).not.toHaveBeenCalled();
  });

  it('does not ask when a value was changed and changed back', () => {
    const { onOpenChange } = setup();
    typeAmount('100');
    typeAmount('');

    escape();

    expect(onOpenChange).toHaveBeenCalledWith(false);
    expect(screen.queryByText('입력한 내용이 사라집니다. 닫을까요?')).toBeNull();
  });

  it('counts a type switch as a change but not a switch back', () => {
    const { onOpenChange } = setup();
    fireEvent.click(screen.getByRole('radio', { name: '수입' }));
    fireEvent.click(screen.getByRole('radio', { name: '지출' }));

    escape();

    expect(onOpenChange).toHaveBeenCalledWith(false);
  });
});

describe('LedgerFormDialogView close attempt in the category step (F11, P2, R30)', () => {
  const CLOSE_TEXT = '입력한 내용이 사라집니다. 닫을까요?';

  async function openPickerWithChange() {
    typeAmount('100');
    fireEvent.click(categoryButton());
    await screen.findByRole('radio', { name: '교통' });
  }

  it('goes back to the form and asks to close when a value changed and 팝업 닫기 is pressed in the step', async () => {
    const { onOpenChange } = setup();
    await openPickerWithChange();

    fireEvent.click(screen.getByRole('button', { name: '팝업 닫기' }));

    expect(screen.getByLabelText('금액')).toBeTruthy();
    expect(screen.getByText(CLOSE_TEXT)).toBeTruthy();
    expect(screen.getByRole('button', { name: '계속 입력' })).toBeTruthy();
    expect(screen.getByRole('button', { name: '닫기' })).toBeTruthy();
    expect(onOpenChange).not.toHaveBeenCalled();
  });

  it('keeps the form and the values with 계속 입력 after that', async () => {
    const { onOpenChange } = setup();
    await openPickerWithChange();
    fireEvent.click(screen.getByRole('button', { name: '팝업 닫기' }));

    fireEvent.click(screen.getByRole('button', { name: '계속 입력' }));

    expect(screen.queryByText(CLOSE_TEXT)).toBeNull();
    expect(amountInput().value).toBe('100');
    expect(onOpenChange).not.toHaveBeenCalled();
  });

  it('closes at once with 팝업 닫기 in the step when nothing changed', async () => {
    const { onOpenChange } = setup();
    fireEvent.click(categoryButton());
    await screen.findByRole('radio', { name: '교통' });

    fireEvent.click(screen.getByRole('button', { name: '팝업 닫기' }));

    expect(onOpenChange).toHaveBeenCalledWith(false);
  });

  it('goes back to the form with a single Esc in the step, without a confirm, changed or not', async () => {
    const { onOpenChange } = setup();
    await openPickerWithChange();

    escape();

    await waitFor(() => expect(screen.getByLabelText('금액')).toBeTruthy());
    expect(screen.queryByText(CLOSE_TEXT)).toBeNull();
    expect(amountInput().value).toBe('100');
    expect(onOpenChange).not.toHaveBeenCalled();
  });
});

describe('LedgerFormDialogView edit (F4)', () => {
  it('opens as 거래 수정 with the values of the ledger and no selected-date label', () => {
    setup({ mode: 'edit', ledger: EXISTING } as Partial<LedgerFormDialogProps>);

    expect(screen.getByRole('dialog', { name: '거래 수정' })).toBeTruthy();
    expect(amountInput().value).toBe('12000');
    expect(dateInput().value).toBe('2026-12-01');
    expect(memoInput().value).toBe('출근');
    expect(paymentInput().value).toBe('카드');
    expect(categoryButton().textContent).toContain('교통');
    expect(screen.getByText('#점심')).toBeTruthy();
    expect(screen.getByText('#회사')).toBeTruthy();
    expect(screen.queryByText('선택한 날짜')).toBeNull();
  });

  it('puts the ledger in a PUT and does not ask for the ledger again', async () => {
    vi.mocked(updateLedger).mockResolvedValue({ ...EXISTING, amount: 13000 });
    const { onSaved } = setup({ mode: 'edit', ledger: EXISTING } as Partial<LedgerFormDialogProps>);
    typeAmount('13000');

    submit();

    await waitFor(() => expect(onSaved).toHaveBeenCalled());
    expect(updateLedger).toHaveBeenCalledWith(10, {
      type: 'EXPENSE',
      categoryId: 2,
      amount: 13000,
      ledgerDate: '2026-12-01',
      memo: '출근',
      paymentMethod: '카드',
      tags: ['점심', '회사'],
    });
    expect(createLedger).not.toHaveBeenCalled();
  });

  it('switches to the first category of the other type when the type is changed', () => {
    setup({ mode: 'edit', ledger: EXISTING } as Partial<LedgerFormDialogProps>);

    fireEvent.click(screen.getByRole('radio', { name: '수입' }));

    expect(categoryButton().textContent).toContain('월급');
  });

  it('has no delete button in create mode', () => {
    setup();

    expect(screen.queryByRole('button', { name: '삭제' })).toBeNull();
  });
});

describe('LedgerFormDialogView inline delete confirm (F4, Q15)', () => {
  function openDeleteConfirm() {
    const rendered = setup({ mode: 'edit', ledger: EXISTING } as Partial<LedgerFormDialogProps>);
    fireEvent.click(screen.getByRole('button', { name: '삭제' }));
    return rendered;
  }

  it('turns the footer into the fixed confirm line without opening another modal and without calling DELETE', () => {
    openDeleteConfirm();

    expect(screen.getByText('이 거래를 삭제할까요? 되돌릴 수 없습니다.')).toBeTruthy();
    expect(screen.getByRole('button', { name: '취소' })).toBeTruthy();
    expect(screen.getByRole('button', { name: '삭제' })).toBeTruthy();
    expect(screen.queryByRole('button', { name: '저장' })).toBeNull();
    expect(screen.getAllByRole('dialog')).toHaveLength(1);
    expect(deleteLedger).not.toHaveBeenCalled();
  });

  it('returns to the original footer with 취소', () => {
    openDeleteConfirm();

    fireEvent.click(screen.getByRole('button', { name: '취소' }));

    expect(screen.queryByText('이 거래를 삭제할까요? 되돌릴 수 없습니다.')).toBeNull();
    expect(screen.getByRole('button', { name: '저장' })).toBeTruthy();
    expect(deleteLedger).not.toHaveBeenCalled();
  });

  it('deletes, refreshes, tells onDeleted and closes with 삭제', async () => {
    vi.mocked(deleteLedger).mockResolvedValue();
    const { onDeleted, onOpenChange } = openDeleteConfirm();

    fireEvent.click(screen.getByRole('button', { name: '삭제' }));

    await waitFor(() => expect(onDeleted).toHaveBeenCalledTimes(1));
    expect(deleteLedger).toHaveBeenCalledWith(10);
    expect(refresh).toHaveBeenCalled();
    expect(onOpenChange).toHaveBeenCalledWith(false);
  });

  it('shows the BE message and closes with a refresh when the ledger is already gone', async () => {
    vi.mocked(deleteLedger).mockRejectedValue(
      failure(404, { code: 'LEDGER_NOT_FOUND', message: '거래를 찾을 수 없습니다.', details: [] }),
    );
    const { onOpenChange } = openDeleteConfirm();

    fireEvent.click(screen.getByRole('button', { name: '삭제' }));

    await waitFor(() => expect(onOpenChange).toHaveBeenCalledWith(false));
    expect(notify).toHaveBeenCalledWith('거래를 찾을 수 없습니다.');
    expect(refresh).toHaveBeenCalled();
  });

  it('treats Esc on the delete confirm as 취소 and keeps the popup open', () => {
    const { onOpenChange } = openDeleteConfirm();

    escape();

    expect(screen.queryByText('이 거래를 삭제할까요? 되돌릴 수 없습니다.')).toBeNull();
    expect(onOpenChange).not.toHaveBeenCalled();
  });
});

describe('LedgerFormDialogView layout (F10)', () => {
  it('uses the shared bottom sheet / modal dialog (sheet variant) with a wide desktop class', () => {
    setup();

    const popup = screen.getByRole('dialog');
    expect(popup.getAttribute('data-slot')).toBe('dialog-content');
    expect(popup.className).toContain('inset-x-0'); // bottom sheet below 640px
    expect(popup.className).toMatch(/sm:w-\[(3\d|4\d|5\d)rem\]/); // widened for two columns on desktop
    expect(within(popup).getByText('기본')).toBeTruthy();
    expect(within(popup).getByText('추가 정보', { selector: 'p' })).toBeTruthy();
  });
});
