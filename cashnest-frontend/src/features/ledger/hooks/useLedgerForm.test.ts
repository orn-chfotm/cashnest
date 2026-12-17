import { act, renderHook } from '@testing-library/react';
import { AxiosError, type AxiosResponse } from 'axios';
import type { ChangeEvent, FormEvent } from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { notify } from '@/shared/lib/notify';
import { createLedger, updateLedger } from '../api/ledger.api';
import type { CategoryOption, LedgerResponse } from '../types/ledger.types';
import { useLedgerForm } from './useLedgerForm';

const refresh = vi.fn();

vi.mock('next/navigation', () => ({ useRouter: () => ({ refresh }) }));
vi.mock('../api/ledger.api', () => ({ createLedger: vi.fn(), updateLedger: vi.fn(), deleteLedger: vi.fn() }));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));
vi.mock('@/shared/lib/notify', () => ({ notify: vi.fn() }));

const FOOD: CategoryOption = { id: 1, type: 'EXPENSE', name: '식비', color: '#F97316', icon: 'UTENSILS' };
const BUS: CategoryOption = { id: 2, type: 'EXPENSE', name: '교통', color: '#3B82F6', icon: 'BUS' };
const SALARY: CategoryOption = { id: 3, type: 'INCOME', name: '월급', color: '#22C55E', icon: 'WALLET' };
const ALLOWANCE: CategoryOption = { id: 4, type: 'INCOME', name: '용돈', color: '#A855F7', icon: 'GIFT' };
const CATEGORIES = [FOOD, BUS, SALARY, ALLOWANCE];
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
  memo: null,
  paymentMethod: '카드',
  tags: [
    { id: 3, name: '점심' },
    { id: 7, name: '회사' },
  ],
};

function failure(status: number, data: object) {
  return new AxiosError('failed', 'ERR_BAD_REQUEST', undefined, undefined, { status, data } as AxiosResponse);
}

type Options = Partial<Parameters<typeof useLedgerForm>[0]>;
type Hook = { current: ReturnType<typeof useLedgerForm> };

function setup(options: Options = {}) {
  const onSaved = vi.fn();
  const onClose = vi.fn();
  const onCategoryStale = vi.fn();
  const rendered = renderHook(() =>
    useLedgerForm({ categories: CATEGORIES, today: TODAY, onSaved, onClose, onCategoryStale, ...options }),
  );
  return { ...rendered, onSaved, onClose, onCategoryStale };
}

function change(result: Hook, name: string, value: string) {
  act(() => {
    result.current.onChange({ target: { name, value } } as ChangeEvent<HTMLInputElement>);
  });
}

async function submit(result: Hook) {
  await act(async () => {
    result.current.onSubmit({ preventDefault: vi.fn() } as unknown as FormEvent<HTMLFormElement>);
  });
}

describe('useLedgerForm initial values (F2, F5, Q8)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('starts as EXPENSE with the first expense category selected and no category missing', () => {
    const { result } = setup();

    expect(result.current.values.type).toBe('EXPENSE');
    expect(result.current.values.categoryId).toBe('1');
    expect(result.current.selectedCategory).toEqual(FOOD);
    expect(result.current.showEmptyCategoryGuide).toBe(false);
  });

  it('uses today as the ledger date when there is no selected date (Q8 safety net)', () => {
    const { result } = setup({ selectedDate: null });

    expect(result.current.values.ledgerDate).toBe(TODAY);
    expect(result.current.isDateFromSelection).toBe(false);
  });

  it('uses the selected date for the + button and the add-here entry (Q8)', () => {
    const { result } = setup({ selectedDate: '2026-12-09' });

    expect(result.current.values.ledgerDate).toBe('2026-12-09');
    expect(result.current.isDateFromSelection).toBe(true);
  });

  it('starts an edit with the LedgerResponse values, ignoring the selected date (F4)', () => {
    const { result } = setup({ ledger: EXISTING, selectedDate: '2026-12-09' });

    expect(result.current.isEdit).toBe(true);
    expect(result.current.isDateFromSelection).toBe(false);
    expect(result.current.values).toEqual({
      type: 'EXPENSE',
      categoryId: '2',
      amount: '12000',
      ledgerDate: '2026-12-01',
      memo: '',
      paymentMethod: '카드',
      tags: ['점심', '회사'],
    });
    expect(result.current.selectedCategory).toEqual(BUS);
  });
});

describe('useLedgerForm type and category (F2, F3)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('selects the first category of the new type and goes back to the first of the old type', () => {
    const { result } = setup();

    act(() => result.current.onSelectType('INCOME'));
    expect(result.current.values.categoryId).toBe('3');
    expect(result.current.selectedCategory).toEqual(SALARY);

    act(() => result.current.onSelectType('EXPENSE'));
    expect(result.current.values.categoryId).toBe('1');
  });

  it('keeps the chosen category when the same type is selected again', () => {
    const { result } = setup();
    act(() => result.current.onSelectCategory(BUS));

    act(() => result.current.onSelectType('EXPENSE'));

    expect(result.current.values.categoryId).toBe('2');
  });

  it('empties the category and shows the guide when the type has no category, then fails submit', async () => {
    const { result } = setup({ categories: [FOOD, BUS] });

    act(() => result.current.onSelectType('INCOME'));

    expect(result.current.values.categoryId).toBe('');
    expect(result.current.selectedCategory).toBeNull();
    expect(result.current.showEmptyCategoryGuide).toBe(true);

    change(result, 'amount', '1000');
    await submit(result);

    expect(result.current.errors.categoryId).toBe('카테고리를 선택해주세요.');
    expect(createLedger).not.toHaveBeenCalled();
  });

  it('switches the type of an edit to the first category of that type', () => {
    const { result } = setup({ ledger: EXISTING });

    act(() => result.current.onSelectType('INCOME'));

    expect(result.current.values.categoryId).toBe('3');
  });
});

describe('useLedgerForm picker step (F8)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('keeps every entered value across the category step and applies the chosen category', () => {
    const { result } = setup();
    change(result, 'amount', '5000');
    change(result, 'ledgerDate', '2026-12-05');
    change(result, 'memo', 'lunch');
    change(result, 'paymentMethod', 'card');
    act(() => result.current.onAddTag('점심'));

    act(() => result.current.openPicker());
    expect(result.current.step).toBe('category');

    act(() => result.current.onSelectCategory(BUS));

    expect(result.current.step).toBe('form');
    expect(result.current.values).toEqual({
      type: 'EXPENSE',
      categoryId: '2',
      amount: '5000',
      ledgerDate: '2026-12-05',
      memo: 'lunch',
      paymentMethod: 'card',
      tags: ['점심'],
    });
    expect(result.current.selectedCategory).toEqual(BUS);
  });

  it('keeps the values and the category when the step is closed without choosing', () => {
    const { result } = setup();
    change(result, 'amount', '5000');

    act(() => result.current.openPicker());
    act(() => result.current.closePicker());

    expect(result.current.step).toBe('form');
    expect(result.current.values.amount).toBe('5000');
    expect(result.current.values.categoryId).toBe('1');
  });

  it('accepts a category that is not in the props yet (registered in the step)', () => {
    const { result } = setup();
    const created: CategoryOption = { id: 99, type: 'EXPENSE', name: '새', color: '#EF4444', icon: 'PIZZA' };

    act(() => result.current.onSelectCategory(created));

    expect(result.current.values.categoryId).toBe('99');
    expect(result.current.selectedCategory).toEqual(created);
  });
});

describe('useLedgerForm isDirty (F11, Q12)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('is false at the start, true after a change and false after changing back', () => {
    const { result } = setup();
    expect(result.current.isDirty).toBe(false);

    change(result, 'amount', '100');
    expect(result.current.isDirty).toBe(true);

    change(result, 'amount', '');
    expect(result.current.isDirty).toBe(false);
  });

  it('is false after switching the type away and back', () => {
    const { result } = setup();

    act(() => result.current.onSelectType('INCOME'));
    expect(result.current.isDirty).toBe(true);

    act(() => result.current.onSelectType('EXPENSE'));
    expect(result.current.isDirty).toBe(false);
  });

  it('is false after adding and removing a tag, true while it is added', () => {
    const { result } = setup();

    act(() => result.current.onAddTag('점심'));
    expect(result.current.isDirty).toBe(true);

    act(() => result.current.onRemoveTag('점심'));
    expect(result.current.isDirty).toBe(false);
  });

  it('compares an edit with the ledger values', () => {
    const { result } = setup({ ledger: EXISTING });
    expect(result.current.isDirty).toBe(false);

    change(result, 'memo', 'x');
    expect(result.current.isDirty).toBe(true);

    change(result, 'memo', '');
    expect(result.current.isDirty).toBe(false);
  });

  it('treats a changed selected date as dirty', () => {
    const { result } = setup({ selectedDate: '2026-12-09' });

    change(result, 'ledgerDate', '2026-12-10');

    expect(result.current.isDirty).toBe(true);
  });
});

describe('useLedgerForm submit (F5, F6)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('shows field errors and does not request when validation fails', async () => {
    const { result } = setup();

    await submit(result);

    expect(createLedger).not.toHaveBeenCalled();
    expect(result.current.errors).toEqual({ amount: '금액을 입력해주세요.' });
  });

  it('creates, refreshes and reports the saved ledger', async () => {
    vi.mocked(createLedger).mockResolvedValue(EXISTING);
    const { result, onSaved } = setup({ selectedDate: '2026-12-09' });
    change(result, 'amount', '12000');
    change(result, 'memo', ' 점심 ');
    act(() => result.current.onAddTag('점심'));

    await submit(result);

    expect(createLedger).toHaveBeenCalledWith({
      type: 'EXPENSE',
      categoryId: 1,
      amount: 12000,
      ledgerDate: '2026-12-09',
      memo: '점심',
      paymentMethod: null,
      tags: ['점심'],
    });
    expect(refresh).toHaveBeenCalledTimes(1);
    expect(onSaved).toHaveBeenCalledWith(EXISTING);
  });

  it('puts an edit to the ledger id', async () => {
    vi.mocked(updateLedger).mockResolvedValue(EXISTING);
    const { result, onSaved } = setup({ ledger: EXISTING });
    change(result, 'amount', '15000');

    await submit(result);

    expect(updateLedger).toHaveBeenCalledWith(10, {
      type: 'EXPENSE',
      categoryId: 2,
      amount: 15000,
      ledgerDate: '2026-12-01',
      memo: null,
      paymentMethod: '카드',
      tags: ['점심', '회사'],
    });
    expect(createLedger).not.toHaveBeenCalled();
    expect(onSaved).toHaveBeenCalledTimes(1);
  });

  it('shows 400 details under the matching fields including tags[0] and the date range field', async () => {
    vi.mocked(createLedger).mockRejectedValue(
      failure(400, {
        code: 'INVALID_INPUT',
        message: '입력값이 올바르지 않습니다.',
        details: [
          { field: 'tags[0]', reason: '태그는 20자 이하로 입력해주세요.' },
          { field: 'ledgerDateInRange', reason: '거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다.' },
          { field: 'amount', reason: '금액은 100억 원 이하로 입력해주세요.' },
          { field: 'unknown', reason: '알 수 없는 오류' },
        ],
      }),
    );
    const { result, onSaved } = setup();
    change(result, 'amount', '5');

    await submit(result);

    expect(result.current.errors.tags).toBe('태그는 20자 이하로 입력해주세요.');
    expect(result.current.errors.ledgerDate).toBe('거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다.');
    expect(result.current.errors.amount).toBe('금액은 100억 원 이하로 입력해주세요.');
    expect(notify).toHaveBeenCalledWith('알 수 없는 오류');
    expect(refresh).not.toHaveBeenCalled();
    expect(onSaved).not.toHaveBeenCalled();
  });

  it('shows the message, refreshes, clears the category and signals on 404 CATEGORY_NOT_FOUND', async () => {
    vi.mocked(createLedger).mockRejectedValue(
      failure(404, { code: 'CATEGORY_NOT_FOUND', message: '카테고리를 찾을 수 없습니다.', details: [] }),
    );
    const { result, onSaved, onCategoryStale } = setup();
    change(result, 'amount', '5');

    await submit(result);

    expect(result.current.notice).toBe('카테고리를 찾을 수 없습니다.');
    expect(refresh).toHaveBeenCalledTimes(1);
    expect(onCategoryStale).toHaveBeenCalledTimes(1);
    expect(result.current.values.categoryId).toBe('');
    expect(result.current.selectedCategory).toBeNull();
    expect(onSaved).not.toHaveBeenCalled();
  });

  it('does the same on 400 LEDGER_CATEGORY_TYPE_MISMATCH', async () => {
    vi.mocked(createLedger).mockRejectedValue(
      failure(400, { code: 'LEDGER_CATEGORY_TYPE_MISMATCH', message: '거래 유형과 카테고리 유형이 다릅니다.', details: [] }),
    );
    const { result, onCategoryStale } = setup();
    change(result, 'amount', '5');

    await submit(result);

    expect(result.current.notice).toBe('거래 유형과 카테고리 유형이 다릅니다.');
    expect(refresh).toHaveBeenCalledTimes(1);
    expect(onCategoryStale).toHaveBeenCalledTimes(1);
  });

  it('notifies, refreshes and closes on 404 LEDGER_NOT_FOUND of an edit (F4)', async () => {
    vi.mocked(updateLedger).mockRejectedValue(
      failure(404, { code: 'LEDGER_NOT_FOUND', message: '거래를 찾을 수 없습니다.', details: [] }),
    );
    const { result, onClose, onSaved } = setup({ ledger: EXISTING });

    await submit(result);

    expect(notify).toHaveBeenCalledWith('거래를 찾을 수 없습니다.');
    expect(refresh).toHaveBeenCalledTimes(1);
    expect(onClose).toHaveBeenCalledTimes(1);
    expect(onSaved).not.toHaveBeenCalled();
  });
});
