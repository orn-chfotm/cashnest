import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { AxiosError, type AxiosResponse } from 'axios';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { AI_NOTICE_MESSAGE } from '@/shared/lib/aiNotice';
import { discardUpload, saveUpload } from '../api/upload.api';
import { DUPLICATE_CHECK_FAILED_MESSAGE, DUPLICATE_UNCHECKED_MESSAGE } from '../lib/uploadMessages';
import type { CandidateValidator } from '../lib/candidateRows';
import type { Candidate, DuplicateMatch, Upload, UploadCategoryOption } from '../types/upload.types';
import { UploadReviewView } from './UploadReview.view';

const router = vi.hoisted(() => ({ push: vi.fn(), refresh: vi.fn() }));
vi.mock('next/navigation', () => ({ useRouter: () => router }));
vi.mock('../api/upload.api', () => ({ saveUpload: vi.fn(), discardUpload: vi.fn() }));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));

const FOOD: UploadCategoryOption = { id: 1, type: 'EXPENSE', name: '식비', color: '#F97316', icon: 'UTENSILS' };
const BUS: UploadCategoryOption = { id: 2, type: 'EXPENSE', name: '교통', color: '#3B82F6', icon: 'BUS' };
const SALARY: UploadCategoryOption = { id: 3, type: 'INCOME', name: '월급', color: '#22C55E', icon: 'WALLET' };
const CATEGORIES = [FOOD, BUS, SALARY];

// 실제 거래 폼 검증은 app의 조립 테스트에서 확인한다(도메인끼리 import하지 않는다)
const validate: CandidateValidator = (values) => ({
  ...(values.amount === ''
    ? { amount: '금액을 입력해주세요.' }
    : /^[1-9]\d*$/.test(values.amount)
      ? {}
      : { amount: '금액은 원 단위 정수로 입력해주세요.' }),
  ...(values.ledgerDate ? {} : { ledgerDate: '거래일을 입력해주세요.' }),
});

const UPLOAD: Upload = {
  id: 5,
  fileName: 'card-12.csv',
  sourceType: 'SPREADSHEET',
  status: 'READY',
  failureCode: null,
  candidateCount: 3,
  errorCount: 0,
  duplicateCount: 0,
  duplicateCheck: 'DONE',
  createdAt: '2026-12-29T03:00:00Z',
  finishedAt: '2026-12-29T03:04:10Z',
  expiresAt: '2027-01-05T03:04:10Z',
};

function candidate(rowNumber: number, overrides: Partial<Candidate> = {}): Candidate {
  return {
    rowNumber,
    type: 'EXPENSE',
    ledgerDate: '2026-12-10',
    amount: 1000 * rowNumber,
    categoryId: 1,
    categoryRecommended: false,
    memo: `메모${rowNumber}`,
    paymentMethod: '카드',
    errors: [],
    duplicate: null,
    ...overrides,
  };
}

function match(overrides: Partial<DuplicateMatch> = {}): DuplicateMatch {
  return {
    source: 'LEDGER',
    rowNumber: null,
    ledgerDate: '2026-12-10',
    type: 'EXPENSE',
    amount: 4800,
    memo: '하늘카페 라떼',
    categoryName: '식비',
    ...overrides,
  };
}

const SUSPECTED = { status: 'SUSPECTED', reason: '같은 가게입니다.', matchCount: 1, matches: [match()] } as const;

function setup(candidates: Candidate[], upload: Partial<Upload> = {}) {
  return render(
    <UploadReviewView
      upload={{ ...UPLOAD, ...upload }}
      candidates={candidates}
      categories={CATEGORIES}
      validate={validate}
    />,
  );
}

const row = (rowNumber: number) => screen.getByRole('group', { name: `${rowNumber}행` });
const rowNames = () =>
  screen.queryAllByRole('group', { name: /^\d+행$/ }).map((element) => element.getAttribute('aria-label'));
const footer = () => screen.getByRole('contentinfo');
const saveButton = () => within(footer()).getByRole('button', { name: /저장/ }) as HTMLButtonElement;
const click = (element: Element) => fireEvent.click(element);
const button = (name: string | RegExp) => screen.getByRole('button', { name });
const dialog = (name: string) => screen.getByRole('dialog', { name });
const popup = () => dialog('거래 후보 수정');
const openRow = (rowNumber: number) => click(row(rowNumber));
const check = (rowNumber: number) => click(screen.getByRole('checkbox', { name: `${rowNumber}행 선택` }));
const bulk = () => screen.getByRole('complementary', { name: '여러 건 한 번에 처리' });
const tile = (scope: HTMLElement, group: string, name: string) =>
  within(within(scope).getByRole('group', { name: group })).getByRole('button', { name });
const input = (label: string | RegExp) => within(popup()).getByLabelText(label) as HTMLInputElement;

function failure(status: number, data: object) {
  return new AxiosError('failed', 'ERR_BAD_REQUEST', undefined, undefined, { status, data } as AxiosResponse);
}

function confirmSave() {
  click(saveButton());
  click(within(screen.getByRole('dialog')).getByRole('button', { name: '저장' }));
}

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('UploadReviewView counts and save confirm', () => {
  const candidates = [
    candidate(1),
    candidate(2, { type: null, categoryId: null }),
    candidate(3, { categoryId: null }),
    candidate(4, { amount: null, categoryId: null, errors: [{ field: 'amount', reason: '값이 없습니다' }] }),
  ];

  it('shows the savable count and the left-out breakdown', () => {
    setup(candidates);

    expect(footer().textContent).toContain('저장 1건');
    expect(footer().textContent).toContain('빠지는 3건');
    expect(footer().textContent).toContain('오류 1 · 유형 없음 1 · 카테고리 없음 1');
    expect(saveButton().textContent).toBe('1건 저장');
  });

  it('disables the save button when nothing can be saved', () => {
    setup([candidate(1, { categoryId: null })]);

    expect(saveButton().disabled).toBe(true);
  });

  it('asks before saving and sends nothing with 더 확인하기, keeping the edits', () => {
    setup(candidates);
    openRow(1);
    fireEvent.change(input(/^메모/), { target: { value: '고친 메모' } });
    click(within(popup()).getByRole('button', { name: '적용' }));

    click(saveButton());
    const confirm = dialog('1건을 저장할까요?');
    expect(confirm.textContent).toContain('빠지는 3건은 저장한 뒤에 다시 볼 수 없습니다.');
    click(within(confirm).getByRole('button', { name: '더 확인하기' }));

    expect(saveUpload).not.toHaveBeenCalled();
    expect(screen.queryByRole('dialog')).toBeNull();
    expect(row(1).textContent).toContain('고친 메모');
  });

  it('says every ledger is saved when no row is left out', () => {
    setup([candidate(1)]);

    click(saveButton());

    expect(dialog('1건을 저장할까요?').textContent).toContain('모든 거래를 저장합니다.');
  });

  it('saves the savable rows and goes to the calendar', async () => {
    vi.mocked(saveUpload).mockResolvedValue({ savedCount: 1 });
    setup(candidates);

    click(saveButton());
    click(within(dialog('1건을 저장할까요?')).getByRole('button', { name: '저장' }));

    await waitFor(() => expect(router.push).toHaveBeenCalledWith('/calendar'));
    expect(saveUpload).toHaveBeenCalledWith(5, [
      { type: 'EXPENSE', categoryId: 1, amount: 1000, ledgerDate: '2026-12-10', memo: '메모1', paymentMethod: '카드' },
    ]);
  });

  it('shows the saving state and blocks the button while saving', () => {
    vi.mocked(saveUpload).mockReturnValue(new Promise(() => {}));
    setup([candidate(1)]);

    confirmSave();

    expect(saveButton().textContent).toBe('1건 저장 중…');
    expect(saveButton().disabled).toBe(true);
  });
});

describe('UploadReviewView save failure', () => {
  it('marks the row by the position in the sent array, even after excluding rows and switching the view', async () => {
    vi.mocked(saveUpload).mockRejectedValue(
      failure(400, {
        code: 'INVALID_INPUT',
        message: '입력값을 확인해주세요.',
        details: [{ field: 'items[1].ledgerDateInRange', reason: '거래일 범위 오류' }],
      }),
    );
    setup([candidate(1), candidate(2), candidate(3), candidate(4, { ledgerDate: '2026-12-20' })]);
    check(2);
    click(within(bulk()).getByRole('button', { name: '1건 빼기' }));
    click(button('카테고리별'));

    confirmSave();

    await waitFor(() => expect(screen.getByRole('alert').textContent).toContain('한 건도 저장되지 않았습니다'));
    click(button(/식비 3건/)); // 접힌 묶음을 펼친다
    // 보낸 순서는 1, 3, 4행이므로 items[1]은 3행이다
    expect(button('3행으로 이동')).toBeTruthy();
    expect(row(3).textContent).toContain('거래일 범위 오류');
    expect(row(4).textContent).not.toContain('거래일 범위 오류');
    click(button('3행으로 이동'));
    expect(within(popup()).getByText('거래일 범위 오류', { selector: 'p' })).toBeTruthy();
  });

  it('shows the message with a way to the list when the upload is gone', async () => {
    vi.mocked(saveUpload).mockRejectedValue(
      failure(404, { code: 'UPLOAD_NOT_FOUND', message: '이미 저장했거나 보관 기간이 지난 결과입니다.', details: [] }),
    );
    setup([candidate(1)]);

    confirmSave();

    await waitFor(() => expect(screen.getByText('이미 저장했거나 보관 기간이 지난 결과입니다.')).toBeTruthy());
    expect(screen.getByRole('link', { name: '업로드 목록으로' }).getAttribute('href')).toBe('/uploads');
  });

  it('reloads the categories when one was deleted', async () => {
    vi.mocked(saveUpload).mockRejectedValue(
      failure(404, { code: 'CATEGORY_NOT_FOUND', message: '카테고리를 찾을 수 없습니다.', details: [] }),
    );
    setup([candidate(1)]);

    confirmSave();

    await waitFor(() => expect(router.refresh).toHaveBeenCalled());
    expect(screen.getByRole('alert').textContent).toContain('카테고리를 찾을 수 없습니다.');
    expect(handleRequestError).not.toHaveBeenCalled();
  });
});

describe('UploadReviewView marks, grouping and filters', () => {
  const candidates = [
    candidate(1),
    candidate(2, { duplicate: { status: 'UNCHECKED', reason: null, matchCount: 1, matches: [match()] } }),
    candidate(3, { duplicate: { ...SUSPECTED, matches: [match()] } }),
    candidate(4, { type: null, categoryId: null }),
    candidate(5, {
      amount: null,
      errors: [{ field: 'amount', reason: '값이 없습니다' }],
      duplicate: { ...SUSPECTED, matches: [match()] },
    }),
  ];

  it('puts the rows to check on top in the order error, no type, suspected, unchecked', () => {
    setup(candidates);

    expect(screen.getByText(/확인 필요 4건/)).toBeTruthy();
    expect(rowNames()).toEqual(['5행', '4행', '3행', '2행', '1행']);
  });

  it('shows both marks and the server reason on a row with error and duplicate, leaving the unread cell empty', () => {
    setup(candidates);

    expect(row(5).textContent).toContain('! 오류');
    expect(row(5).textContent).toContain('= 중복 의심');
    expect(row(5).textContent).toContain('금액: 값이 없습니다');
    expect(row(4).textContent).toContain('유형 없음');
  });

  it('lists a row with error and duplicate under both filters and filters rows without type', () => {
    setup(candidates);

    click(button('! 오류 1'));
    expect(rowNames()).toEqual(['5행']);
    click(button('= 중복 의심 2'));
    expect(rowNames()).toEqual(['5행', '3행']);
    click(button('유형 없음 1'));
    expect(rowNames()).toEqual(['4행']);
  });

  it('clears the selection when the filter changes', () => {
    setup(candidates);
    check(1);

    click(button('! 오류 1'));

    expect(screen.queryByRole('complementary', { name: '여러 건 한 번에 처리' })).toBeNull();
  });

  it('selects every row that matches the filter with the header checkbox', () => {
    setup(candidates);
    click(button('= 중복 의심 2'));

    click(screen.getByRole('checkbox', { name: '보이는 조건 전체 선택' }));

    expect(bulk().textContent).toContain('2건 선택됨');
  });

  it('keeps edits and exclusions when the view changes, and pages category groups by 50', () => {
    const many = Array.from({ length: 60 }, (_, index) => candidate(index + 1));
    setup(many);
    openRow(1);
    fireEvent.change(input(/^메모/), { target: { value: '고친 메모' } });
    click(within(popup()).getByRole('button', { name: '적용' }));
    check(2);
    click(within(bulk()).getByRole('button', { name: '1건 빼기' }));

    click(button('카테고리별'));
    expect(rowNames()).toEqual([]);
    click(button(/식비 60건/));

    expect(rowNames()).toHaveLength(50);
    expect(row(1).textContent).toContain('고친 메모');
    expect(row(2).textContent).toContain('저장에서 뺌');
    click(button(/50건 더 보기/));
    expect(rowNames()).toHaveLength(60);
    click(button('날짜순'));
    expect(row(2).textContent).toContain('저장에서 뺌');
  });
});

describe('UploadReviewView popup and compare table', () => {
  it('shows the error reason, the unchecked notice and the compare table without the first-item note', () => {
    setup([
      candidate(1, {
        amount: null,
        errors: [{ field: 'amount', reason: '값이 없습니다' }],
        duplicate: { status: 'UNCHECKED', reason: null, matchCount: 2, matches: [match(), match()] },
      }),
    ]);

    openRow(1);

    expect(input('금액').value).toBe('');
    expect(popup().textContent).toContain('값이 없습니다');
    expect(popup().textContent).toContain(DUPLICATE_UNCHECKED_MESSAGE);
    expect(popup().textContent).not.toContain('첫 번째 거래');
    expect(within(popup()).getByRole('table')).toBeTruthy();
  });

  it('titles the columns from the ledger and the earlier file row, shows 외 n건 and the type of both sides', () => {
    setup([
      candidate(8, {
        type: null,
        categoryId: null,
        duplicate: {
          status: 'SUSPECTED',
          reason: '이유 문장',
          matchCount: 5,
          matches: [match(), match(), match({ source: 'FILE', rowNumber: 3, type: null })],
        },
      }),
    ]);

    openRow(8);

    const table = within(popup()).getByRole('table');
    const heads = within(table).getAllByRole('columnheader').map((cell) => cell.textContent);
    expect(heads).toEqual(['항목', '이 파일의 행', '내 가계부 1', '내 가계부 2', '이 파일의 3행']);
    const typeRow = within(table).getByRole('row', { name: /^유형/ });
    expect(within(typeRow).getAllByRole('cell').map((cell) => cell.textContent)).toEqual([
      '유형 없음',
      '지출',
      '지출',
      '유형 없음',
    ]);
    expect(popup().textContent).toContain('외 2건');
    expect(popup().textContent).toContain('이유: 이유 문장');
    expect(popup().textContent).toContain('첫 번째 거래에 대한 이유');
  });

  it('titles a single ledger match as 내 가계부의 비슷한 거래 and keeps the duplicate mark after editing', () => {
    setup([candidate(1, { duplicate: { ...SUSPECTED, matches: [match()] } })]);
    openRow(1);
    expect(within(popup()).getByRole('columnheader', { name: '내 가계부의 비슷한 거래' })).toBeTruthy();

    fireEvent.change(input('금액'), { target: { value: '7,700' } });
    expect(within(popup()).getByRole('row', { name: /^금액/ }).textContent).toContain('7,700원');
    click(within(popup()).getByRole('button', { name: '다른 거래예요 · 넣기' }));

    expect(row(1).textContent).toContain('= 중복 의심');
    expect(row(1).textContent).toContain('-7,700');
  });

  it('discards the draft on close and keeps it when moving to the next row', () => {
    setup([candidate(1), candidate(2)]);
    openRow(1);
    fireEvent.change(input(/^메모/), { target: { value: '버릴 값' } });
    click(within(popup()).getByRole('button', { name: '닫기' }));
    expect(row(1).textContent).not.toContain('버릴 값');

    openRow(1);
    fireEvent.change(input(/^메모/), { target: { value: '남는 값' } });
    click(within(popup()).getByRole('button', { name: '다음 ›' }));

    expect(input(/^메모/).value).toBe('메모2');
    click(within(popup()).getByRole('button', { name: '닫기' }));
    expect(row(1).textContent).toContain('남는 값');
  });

  it('moves to the next row to check after handling one', () => {
    setup([
      candidate(1, { duplicate: { ...SUSPECTED, matches: [match()] } }),
      candidate(2, { duplicate: { ...SUSPECTED, matches: [match()] } }),
    ]);
    openRow(1);

    click(within(popup()).getByRole('button', { name: '중복이에요 · 빼기' }));

    expect(input(/^메모/).value).toBe('메모2');
    expect(screen.getByText(/확인 필요 1건/)).toBeTruthy();
  });

  it('shows both category lists for a row without type and sets the type with the category', () => {
    setup([candidate(1, { type: null, categoryId: null })]);
    openRow(1);
    expect(within(popup()).getByRole('group', { name: '지출 카테고리' })).toBeTruthy();

    click(tile(popup(), '수입 카테고리', '월급'));

    expect(within(popup()).getByRole('button', { name: '수입' }).getAttribute('aria-pressed')).toBe('true');
    expect(within(popup()).queryByRole('group', { name: '지출 카테고리' })).toBeNull();
  });

  it('clears the category when the type button changes the type', () => {
    setup([candidate(1)]);
    openRow(1);

    click(within(popup()).getByRole('button', { name: '수입' }));

    expect(tile(popup(), '수입 카테고리', '월급').getAttribute('aria-pressed')).toBe('false');
    expect(within(popup()).queryByRole('group', { name: '지출 카테고리' })).toBeNull();
  });
});

describe('UploadReviewView bulk assign and undo', () => {
  const candidates = [
    candidate(1, { categoryId: null }),
    candidate(2, { type: 'INCOME', categoryId: null }),
    candidate(3, { type: null, categoryId: null }),
  ];
  const selectAll = () => click(screen.getByRole('checkbox', { name: '보이는 조건 전체 선택' }));

  it('splits the selection by type and applies a category only to that part', () => {
    setup(candidates);
    selectAll();

    click(tile(bulk(), '지출 1건의 카테고리', '교통'));

    expect(row(1).textContent).toContain('교통');
    expect(row(2).textContent).toContain('카테고리 없음');
    expect(row(3).textContent).toContain('유형 없음');
    expect(bulk().textContent).toContain('2건 선택됨');
  });

  it('sets the type of rows without type and undo restores type and category', () => {
    setup(candidates);
    selectAll();

    click(tile(bulk(), '유형 없음 1건의 수입 카테고리', '월급'));
    expect(row(3).textContent).toContain('수입');
    expect(row(3).textContent).toContain('월급');
    click(button('되돌리기'));

    expect(row(3).textContent).toContain('유형 없음');
    expect(row(3).textContent).toContain('카테고리 없음');
    expect(screen.queryByRole('button', { name: '되돌리기' })).toBeNull();
  });

  it('removes 되돌리기 after the next change', () => {
    setup(candidates);
    selectAll();
    click(tile(bulk(), '지출 1건의 카테고리', '교통'));
    expect(button('되돌리기')).toBeTruthy();

    click(within(bulk()).getByRole('button', { name: '2건 빼기' }));

    expect(screen.queryByRole('button', { name: '되돌리기' })).toBeNull();
  });
});

describe('UploadReviewView header states', () => {
  it('shows the file, dates in Seoul time and the AI notice', () => {
    setup([candidate(1)]);

    expect(screen.getByText('card-12.csv')).toBeTruthy();
    expect(screen.getByText(/12월 29일 처리 · 1월 5일까지 보관/)).toBeTruthy();
    expect(screen.getByText(AI_NOTICE_MESSAGE)).toBeTruthy();
    expect(screen.queryByText(DUPLICATE_CHECK_FAILED_MESSAGE)).toBeNull();
  });

  it('hides the AI notice for a template unless the check was done, and reports a failed check', () => {
    setup([candidate(1)], { sourceType: 'TEMPLATE', duplicateCheck: 'FAILED' });

    expect(screen.queryByText(AI_NOTICE_MESSAGE)).toBeNull();
    expect(screen.getByText(DUPLICATE_CHECK_FAILED_MESSAGE)).toBeTruthy();
  });

  it('shows the empty state for zero candidates', () => {
    setup([]);

    expect(screen.getByText('거래를 찾지 못했습니다')).toBeTruthy();
    expect(screen.getByRole('link', { name: '직접 입력' }).getAttribute('href')).toBe('/calendar');
    expect(screen.getByRole('link', { name: '다른 파일 올리기' }).getAttribute('href')).toBe('/uploads');
  });

  it('discards the result after a confirm and goes to the list', async () => {
    vi.mocked(discardUpload).mockResolvedValue();
    setup([candidate(1)]);
    click(button('이 결과 버리기'));
    expect(discardUpload).not.toHaveBeenCalled();

    click(within(dialog('이 결과를 버릴까요?')).getByRole('button', { name: '버리기' }));

    await waitFor(() => expect(router.push).toHaveBeenCalledWith('/uploads'));
    expect(discardUpload).toHaveBeenCalledWith(5);
  });
});

describe('UploadReviewView leave confirm', () => {
  const edit = () => {
    check(1);
    click(within(bulk()).getByRole('button', { name: '1건 빼기' }));
  };
  const beforeUnload = () => {
    const event = new Event('beforeunload', { cancelable: true });
    window.dispatchEvent(event);
    return event.defaultPrevented;
  };

  it('does not block leaving without edits', () => {
    setup([candidate(1)]);

    expect(beforeUnload()).toBe(false);
  });

  it('blocks reload after an edit and asks before an in-app link', () => {
    setup([candidate(1)]);
    edit();

    expect(beforeUnload()).toBe(true);
    click(screen.getByRole('link', { name: '‹ 업로드 목록' }));

    const confirm = dialog('고친 내용을 버리고 나갈까요?');
    expect(router.push).not.toHaveBeenCalled();
    click(within(confirm).getByRole('button', { name: '계속 고치기' }));
    expect(screen.queryByRole('dialog')).toBeNull();
    click(screen.getByRole('link', { name: '‹ 업로드 목록' }));
    click(within(dialog('고친 내용을 버리고 나갈까요?')).getByRole('button', { name: '나가기' }));
    expect(router.push).toHaveBeenCalledWith('/uploads');
  });
});
