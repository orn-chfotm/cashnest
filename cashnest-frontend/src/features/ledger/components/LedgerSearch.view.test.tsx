import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { searchTags } from '../api/tag.api';
import type { CategoryOption, LedgerResponse, LedgerSearch } from '../types/ledger.types';
import { LedgerSearchView, type LedgerSearchProps } from './LedgerSearch.view';

const push = vi.fn();
const refresh = vi.fn();
// created by vi.hoisted so this test does not import the category module (structure rule 3, P5)
const listCategories = vi.hoisted(() => vi.fn());

vi.mock('next/navigation', () => ({ useRouter: () => ({ push, refresh }) }));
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

function ledger(id: number, ledgerDate: string, overrides: Partial<LedgerResponse> = {}): LedgerResponse {
  return {
    id,
    type: 'EXPENSE',
    amount: 1000 * id,
    ledgerDate,
    categoryId: 1,
    categoryName: '식비',
    categoryColor: '#F97316',
    categoryIcon: 'UTENSILS',
    memo: `메모${id}`,
    paymentMethod: null,
    tags: [],
    ...overrides,
  };
}

const ITEMS = [
  ledger(1, '2026-12-14', { tags: [{ id: 5, name: '점심' }] }),
  ledger(2, '2026-12-09'),
  ledger(3, '2026-12-09', { categoryName: '교통', categoryId: 2 }),
];

function page(items: LedgerResponse[], extra: Partial<{ page: number; totalElements: number; totalPages: number }> = {}) {
  return {
    ok: true as const,
    data: { items, page: 0, size: 20, totalElements: items.length, totalPages: 1, ...extra },
  };
}

function setup(condition: LedgerSearch = { page: 0 }, ledgers: LedgerSearchProps['ledgers'] = page(ITEMS)) {
  return render(<LedgerSearchView condition={condition} categories={CATEGORIES} ledgers={ledgers} />);
}

const panel = () => screen.getByRole('search', { name: '거래 검색 조건' });

beforeEach(() => {
  vi.mocked(searchTags).mockResolvedValue([]);
});

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('LedgerSearchView header (V4)', () => {
  it('has a back link to calendar named "캘린더로" and no add-ledger button', () => {
    setup();

    expect(screen.getByRole('link', { name: '캘린더로' }).getAttribute('href')).toBe('/calendar');
    expect(screen.queryByRole('button', { name: /거래 (추가|등록)/ })).toBeNull();
  });
});

describe('filter panel (V2, V6)', () => {
  it('starts from the url condition', () => {
    setup({ page: 0, from: '2026-12-01', to: '2026-12-17', type: 'EXPENSE', categoryId: 2, keyword: '점심' });

    const view = within(panel());
    expect((view.getByLabelText('시작일') as HTMLInputElement).value).toBe('2026-12-01');
    expect((view.getByLabelText('종료일') as HTMLInputElement).value).toBe('2026-12-17');
    expect((view.getByRole('radio', { name: '지출' }) as HTMLInputElement).checked).toBe(true);
    expect((view.getByLabelText('카테고리') as HTMLSelectElement).value).toBe('2');
    expect((view.getByLabelText('검색어 (메모)') as HTMLInputElement).value).toBe('점심');
  });

  it('changes the url only when 검색 is pressed, and goes back to page 0', () => {
    setup({ page: 2 });
    const view = within(panel());

    fireEvent.change(view.getByLabelText('시작일'), { target: { value: '2026-12-01' } });
    fireEvent.change(view.getByLabelText('종료일'), { target: { value: '2026-12-17' } });
    fireEvent.click(view.getByRole('radio', { name: '지출' }));
    fireEvent.change(view.getByLabelText('카테고리'), { target: { value: '2' } });
    fireEvent.change(view.getByLabelText('검색어 (메모)'), { target: { value: '점심' } });
    expect(push).not.toHaveBeenCalled();

    fireEvent.click(view.getByRole('button', { name: '검색' }));

    expect(push).toHaveBeenCalledTimes(1);
    const url = new URL(push.mock.calls[0][0] as string, 'http://localhost');
    expect(url.pathname).toBe('/ledgers');
    expect(Object.fromEntries(url.searchParams)).toEqual({
      from: '2026-12-01',
      to: '2026-12-17',
      type: 'EXPENSE',
      categoryId: '2',
      keyword: '점심',
    });
  });

  it('passes % and _ of the keyword as they are (url-encoded only)', () => {
    setup();
    const view = within(panel());

    fireEvent.change(view.getByLabelText('검색어 (메모)'), { target: { value: '50%' } });
    fireEvent.click(view.getByRole('button', { name: '검색' }));
    expect(push).toHaveBeenLastCalledWith('/ledgers?keyword=50%25');

    fireEvent.change(view.getByLabelText('검색어 (메모)'), { target: { value: 'a_b' } });
    fireEvent.click(view.getByRole('button', { name: '검색' }));
    expect(push).toHaveBeenLastCalledWith('/ledgers?keyword=a_b');
  });

  it('submits with Enter in the keyword input', () => {
    setup();
    fireEvent.change(within(panel()).getByLabelText('검색어 (메모)'), { target: { value: '커피' } });

    fireEvent.submit(within(panel()).getByLabelText('검색어 (메모)'));

    expect(push).toHaveBeenCalledWith('/ledgers?keyword=%EC%BB%A4%ED%94%BC');
  });

  it('clears the inputs and goes to /ledgers on 초기화', () => {
    setup({ page: 1, type: 'INCOME', keyword: 'a', from: '2026-12-01' });
    const view = within(panel());

    fireEvent.click(view.getByRole('button', { name: '초기화' }));

    expect(push).toHaveBeenCalledWith('/ledgers');
    expect((view.getByLabelText('검색어 (메모)') as HTMLInputElement).value).toBe('');
    expect((view.getByLabelText('시작일') as HTMLInputElement).value).toBe('');
    expect((view.getByRole('radio', { name: '전체' }) as HTMLInputElement).checked).toBe(true);
  });

  it('lists only the categories of the chosen type, and all grouped when the type is 전체', () => {
    setup();
    const select = within(panel()).getByLabelText('카테고리') as HTMLSelectElement;
    const names = () => Array.from(select.options).map((option) => option.text);

    expect(names()).toEqual(['전체', '식비', '교통', '월급']);

    fireEvent.click(within(panel()).getByRole('radio', { name: '수입' }));
    expect(names()).toEqual(['전체', '월급']);
  });

  it('drops the chosen category when a type that does not include it is picked', () => {
    setup({ page: 0, categoryId: 1 });
    const view = within(panel());

    fireEvent.click(view.getByRole('radio', { name: '수입' }));
    fireEvent.click(view.getByRole('button', { name: '검색' }));

    expect(push).toHaveBeenCalledWith('/ledgers?type=INCOME');
  });
});

describe('tag filter (T5)', () => {
  it('shows the tag of the url as a chip named from the results, and removing it drops tagId', () => {
    setup({ page: 0, tagId: 5 });
    const view = within(panel());

    expect(view.getByText('#점심')).toBeTruthy();
    fireEvent.click(view.getByRole('button', { name: '점심 태그 삭제' }));
    fireEvent.click(view.getByRole('button', { name: '검색' }));

    expect(push).toHaveBeenCalledWith('/ledgers');
  });

  it('keeps tagId in the search even when the name is unknown (no results)', () => {
    setup({ page: 0, tagId: 9 }, page([]));
    const view = within(panel());

    expect(view.getByText('#선택한 태그')).toBeTruthy();
    fireEvent.click(view.getByRole('button', { name: '검색' }));

    expect(push).toHaveBeenCalledWith('/ledgers?tagId=9');
  });

  it('picks one existing tag from GET /api/tags and searches with its tagId', async () => {
    vi.mocked(searchTags).mockResolvedValue([
      { id: 7, name: '회사', usageCount: 3, lastUsedAt: '2026-12-14T03:30:00Z' },
      { id: 8, name: '회사밥', usageCount: 1, lastUsedAt: '2026-12-10T03:30:00Z' },
    ]);
    setup();
    const view = within(panel());

    fireEvent.change(view.getByRole('combobox', { name: '태그' }), { target: { value: '회사' } });
    const option = await screen.findByRole('option', { name: /#회사밥/ }, { timeout: 2000 });
    expect(searchTags).toHaveBeenCalledWith('회사', expect.anything());
    fireEvent.click(option);

    expect(view.getByText('#회사밥')).toBeTruthy();
    expect(view.queryByRole('combobox', { name: '태그' })).toBeNull(); // one tag only
    fireEvent.click(view.getByRole('button', { name: '검색' }));
    expect(push).toHaveBeenCalledWith('/ledgers?tagId=8');
  });
});

describe('result (V3, V6)', () => {
  it('shows the total and groups the current page items by date with headings', () => {
    setup({ page: 0 }, page(ITEMS, { totalElements: 37, totalPages: 2 }));

    expect(screen.getByText(/총 37건/)).toBeTruthy();
    const headings = screen.getAllByRole('heading', { level: 3 }).map((heading) => heading.textContent);
    expect(headings).toEqual(['12월 14일 (월)', '12월 9일 (수)']);

    const second = screen.getByRole('heading', { name: '12월 9일 (수)' }).closest('section') as HTMLElement;
    expect(within(second).getAllByRole('listitem').length).toBe(2);
    expect(second.textContent).toContain('-2,000원');
    expect(second.textContent).toContain('메모3');
  });

  it('keeps the filters in the page links', () => {
    setup({ page: 0, keyword: '점심' }, page(ITEMS, { totalElements: 37, totalPages: 2 }));

    expect(screen.getByRole('link', { name: '2' }).getAttribute('href')).toBe('/ledgers?keyword=%EC%A0%90%EC%8B%AC&page=1');
  });

  it('shows a guide for 0 results and no page numbers', () => {
    setup({ page: 0, keyword: 'zzz' }, page([]));

    expect(screen.getByText('조건에 맞는 거래가 없습니다. 조건을 바꿔 다시 검색해보세요.')).toBeTruthy();
    expect(screen.queryByRole('link', { name: '1' })).toBeNull();
  });
});

describe('400 and other failures (V4)', () => {
  const fail = (status: number, message: string, details: { field: string; reason: string }[] = []) => ({
    ok: false as const,
    status,
    error: { code: 'X', message, details },
  });

  it('shows the dateRangeValid reason in the filter panel, not as a screen error', () => {
    setup(
      { page: 0, from: '2026-12-20', to: '2026-12-01' },
      fail(400, '입력값이 올바르지 않습니다.', [{ field: 'dateRangeValid', reason: '시작일은 종료일보다 늦을 수 없습니다.' }]),
    );

    expect(within(panel()).getByText('시작일은 종료일보다 늦을 수 없습니다.')).toBeTruthy();
    expect(within(panel()).getByLabelText('시작일')).toBeTruthy(); // inputs stay usable
  });

  it('shows the keyword reason in the filter panel', () => {
    setup(
      { page: 0, keyword: 'x'.repeat(51) },
      fail(400, '입력값이 올바르지 않습니다.', [{ field: 'keyword', reason: '검색어는 50자 이하로 입력해주세요.' }]),
    );

    expect(within(panel()).getByText('검색어는 50자 이하로 입력해주세요.')).toBeTruthy();
  });

  it('shows the message in the panel when a 400 has no details', () => {
    setup({ page: 0 }, fail(400, '잘못된 요청입니다.'));

    expect(within(panel()).getByText('잘못된 요청입니다.')).toBeTruthy();
  });

  it('shows the dateRangeValid reason in the mobile-only error area of the result', () => {
    setup(
      { page: 0, from: '2026-12-20', to: '2026-12-01' },
      fail(400, '입력값이 올바르지 않습니다.', [{ field: 'dateRangeValid', reason: '시작일은 종료일보다 늦을 수 없습니다.' }]),
    );

    const area = screen.getByRole('alert', { name: '검색 조건 오류' });
    expect(area.textContent).toBe('시작일은 종료일보다 늦을 수 없습니다.');
    expect(area.className).toContain('sm:hidden');
  });

  it('shows the keyword reason in the mobile-only error area of the result', () => {
    setup(
      { page: 0, keyword: 'x'.repeat(51) },
      fail(400, '입력값이 올바르지 않습니다.', [{ field: 'keyword', reason: '검색어는 50자 이하로 입력해주세요.' }]),
    );

    expect(screen.getByRole('alert', { name: '검색 조건 오류' }).textContent).toBe('검색어는 50자 이하로 입력해주세요.');
  });

  it('has no mobile error area when the response is not a 400', () => {
    setup({ page: 0 }, fail(403, '접근 권한이 없습니다.'));

    expect(screen.queryByRole('alert', { name: '검색 조건 오류' })).toBeNull();
  });

  it('renders the message of another 4xx in the result area', () => {
    setup({ page: 0 }, fail(403, '접근 권한이 없습니다.'));

    expect(within(panel()).queryByText('접근 권한이 없습니다.')).toBeNull();
    expect(screen.getByRole('alert').textContent).toBe('접근 권한이 없습니다.');
  });
});

describe('edit popup (V3)', () => {
  it('opens the edit popup of the pressed item and closes it without changes', async () => {
    setup();

    fireEvent.click(screen.getByRole('button', { name: /메모3/ }));
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText('거래 수정')).toBeTruthy();
    expect((within(dialog).getByLabelText('금액') as HTMLInputElement).value).toContain('3');

    fireEvent.click(within(dialog).getByRole('button', { name: '취소' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
  });
});

describe('mobile (V6)', () => {
  it('has a memo search input that searches by keyword with Enter', () => {
    setup();
    const input = screen.getByLabelText('메모 검색');

    fireEvent.change(input, { target: { value: '50%' } });
    expect(push).not.toHaveBeenCalled();
    fireEvent.submit(input);

    expect(push).toHaveBeenCalledWith('/ledgers?keyword=50%25');
  });

  it('opens the same filter panel in a sheet from the 필터 button, and closes it on 검색', async () => {
    setup({ page: 0, type: 'INCOME' });

    fireEvent.click(screen.getByRole('button', { name: '필터' }));
    const dialog = await screen.findByRole('dialog', { name: '필터' });
    expect((within(dialog).getByRole('radio', { name: '수입' }) as HTMLInputElement).checked).toBe(true);

    fireEvent.change(within(dialog).getByLabelText('검색어 (메모)'), { target: { value: '월급' } });
    await act(async () => {
      fireEvent.click(within(dialog).getByRole('button', { name: '검색' }));
    });

    expect(push).toHaveBeenCalledWith('/ledgers?type=INCOME&keyword=%EC%9B%94%EA%B8%89');
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
  });
});
