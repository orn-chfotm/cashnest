import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { PageResult } from '@/shared/api/types';
import { getLedgerDayPage } from '../api/ledgerDay.api';
import type {
  CalendarQuery,
  CategoryOption,
  DailySummaryResponse,
  LedgerResponse,
} from '../types/ledger.types';
import { LedgerCalendarView } from './LedgerCalendar.view';
import type { LedgerFormDialogProps } from './LedgerFormDialog.view';

const push = vi.fn();
const replace = vi.fn();
const refresh = vi.fn();

vi.mock('next/navigation', () => ({ useRouter: () => ({ push, replace, refresh }) }));
vi.mock('../api/ledgerDay.api', () => ({ getLedgerDayPage: vi.fn() }));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));
// 팝업은 PA6의 것이며 자체 테스트가 있다. 여기서는 홈이 팝업을 어떻게 열었는지 보여 주고
// 테스트가 저장·삭제·닫기 콜백을 직접 호출할 수 있게 하는 대역이다.
vi.mock('./LedgerFormDialog.view', () => ({
  LedgerFormDialogView: (props: LedgerFormDialogProps) =>
    props.open ? (
      <div
        role="dialog"
        data-mode={props.mode}
        data-initial-date={props.mode === 'create' ? (props.initialDate ?? '') : ''}
        data-ledger-id={props.mode === 'edit' ? props.ledger.id : ''}
        data-today={props.today}
      >
        <button type="button" onClick={() => { props.onSaved?.(SAVED); props.onOpenChange(false); }}>
          mock-save
        </button>
        <button type="button" onClick={() => { props.onDeleted?.(); props.onOpenChange(false); }}>
          mock-delete
        </button>
        <button type="button" onClick={() => props.onOpenChange(false)}>
          mock-close
        </button>
      </div>
    ) : null,
}));

beforeEach(() => {
  vi.clearAllMocks();
});

afterEach(cleanup);

const CATEGORIES: CategoryOption[] = [{ id: 1, type: 'EXPENSE', name: '교통', color: '#3B82F6', icon: 'BUS' }];

const ledger = (id: number, categoryName: string, ledgerDate = '2026-12-09'): LedgerResponse => ({
  id,
  type: 'EXPENSE',
  amount: 1000 * id,
  ledgerDate,
  categoryId: 1,
  categoryName,
  categoryColor: '#3B82F6',
  categoryIcon: 'BUS',
  memo: null,
  paymentMethod: null,
  tags: [],
});

const BUS = ledger(1, '교통');
const COFFEE = ledger(2, '카페·간식');
let SAVED: LedgerResponse = ledger(9, '교통', '2026-12-20');

const CALENDAR: DailySummaryResponse = {
  yearMonth: '2026-12',
  income: 3250000,
  expense: 162900,
  items: [
    { date: '2026-12-09', income: 0, expense: 6250, count: 2 },
    { date: '2026-12-10', income: 3250000, expense: 0, count: 1 },
  ],
};

const day = (items: LedgerResponse[], totalPages = 1, totalElements = items.length): PageResult<LedgerResponse> => ({
  items,
  page: 0,
  size: 100,
  totalElements,
  totalPages,
});

function setup(
  props: { query?: CalendarQuery; calendar?: DailySummaryResponse; ledgers?: PageResult<LedgerResponse> } = {},
) {
  return render(
    <LedgerCalendarView
      query={props.query ?? { month: '2026-12', date: '2026-12-09' }}
      today="2026-12-17"
      calendar={props.calendar ?? CALENDAR}
      categories={CATEGORIES}
      ledgers={props.ledgers ?? day([BUS, COFFEE])}
    />,
  );
}

const dayButton = (dayNumber: number) => screen.getByRole('button', { name: new RegExp(`^12월 ${dayNumber}일`) });
const popup = () => screen.queryByRole('dialog');

describe('LedgerCalendarView header (H7, H8, H10)', () => {
  it('has the page title, a search link to /ledgers and the register buttons', () => {
    setup();

    expect(screen.getByRole('heading', { level: 1, name: '캘린더' })).toBeTruthy();
    expect(screen.getByRole('link', { name: '검색' }).getAttribute('href')).toBe('/ledgers');
    // 데스크톱 헤더 버튼과 모바일 떠 있는 버튼
    expect(screen.getAllByRole('button', { name: '거래 등록' })).toHaveLength(2);
  });
});

describe('LedgerCalendarView 가져오기 진입', () => {
  const renderWithCount = (uploadCheckCount?: number) =>
    render(
      <LedgerCalendarView
        query={{ month: '2026-12', date: '2026-12-09' }}
        today="2026-12-17"
        calendar={CALENDAR}
        categories={CATEGORIES}
        ledgers={day([BUS, COFFEE])}
        uploadCheckCount={uploadCheckCount}
      />,
    );

  it('확인할 것이 있으면 /uploads 링크에 건수를 보인다', () => {
    renderWithCount(3);

    const link = screen.getByRole('link', { name: '가져오기, 확인할 업로드 3건' });
    expect(link.getAttribute('href')).toBe('/uploads');
    expect(within(link).getByText('3')).toBeTruthy();
  });

  it('0건이면 건수를 보이지 않는다', () => {
    renderWithCount(0);

    const link = screen.getByRole('link', { name: '가져오기' });
    expect(link.getAttribute('href')).toBe('/uploads');
    expect(within(link).queryByText('0')).toBeNull();
  });
});

describe('LedgerCalendarView month head (H5, H11)', () => {
  it('shows the month and the month totals with income, expense and their balance', () => {
    setup();

    expect(screen.getByRole('heading', { name: '2026년 12월' })).toBeTruthy();
    expect(screen.getAllByText('+3,250,000원').length).toBeGreaterThan(0);
    expect(screen.getAllByText('-162,900원').length).toBeGreaterThan(0);
    expect(screen.getByText('+3,087,100원')).toBeTruthy();
  });

  it('moves the month with push (history per month) and selects the 1st of the other month', () => {
    setup();

    fireEvent.click(screen.getByRole('button', { name: '이전 달' }));
    fireEvent.click(screen.getByRole('button', { name: '다음 달' }));

    expect(push).toHaveBeenNthCalledWith(1, '/calendar?month=2026-11&date=2026-11-01');
    expect(push).toHaveBeenNthCalledWith(2, '/calendar?month=2027-01&date=2027-01-01');
    expect(replace).not.toHaveBeenCalled();
  });

  it('selects today when the move lands on the current month (Q11)', () => {
    setup({ query: { month: '2026-11', date: '2026-11-01' }, calendar: { ...CALENDAR, yearMonth: '2026-11' } });

    fireEvent.click(screen.getByRole('button', { name: '다음 달' }));

    expect(push).toHaveBeenCalledWith('/calendar?month=2026-12&date=2026-12-17');
  });

  it('goes back to the first entry (this month, today) with the 오늘 button', () => {
    setup({ query: { month: '2026-09', date: '2026-09-01' }, calendar: { ...CALENDAR, yearMonth: '2026-09' } });

    fireEvent.click(screen.getByRole('button', { name: '오늘' }));

    expect(push).toHaveBeenCalledWith('/calendar');
  });

  it('disables the previous button at 2000-01', () => {
    setup({ query: { month: '2000-01', date: '2000-01-01' }, calendar: { ...CALENDAR, yearMonth: '2000-01' } });

    expect((screen.getByRole('button', { name: '이전 달' }) as HTMLButtonElement).disabled).toBe(true);
    expect((screen.getByRole('button', { name: '다음 달' }) as HTMLButtonElement).disabled).toBe(false);
  });

  it('disables the next button at 2099-12', () => {
    setup({ query: { month: '2099-12', date: '2099-12-01' }, calendar: { ...CALENDAR, yearMonth: '2099-12' } });

    expect((screen.getByRole('button', { name: '다음 달' }) as HTMLButtonElement).disabled).toBe(true);
    expect((screen.getByRole('button', { name: '이전 달' }) as HTMLButtonElement).disabled).toBe(false);
  });
});

describe('LedgerCalendarView date selection (H5, H6)', () => {
  it('selects a date with replace and no scroll, keeping the month', () => {
    setup();

    fireEvent.click(dayButton(20));

    expect(replace).toHaveBeenCalledWith('/calendar?month=2026-12&date=2026-12-20', { scroll: false });
    expect(push).not.toHaveBeenCalled();
  });

  it('lists the selected date for desktop and for the mobile panel with the daily-summary line', () => {
    setup();

    expect(screen.getAllByRole('heading', { name: '12월 9일 (수)' })).toHaveLength(2);
    expect(screen.getAllByText('지출 -6,250원 · 2건')).toHaveLength(2);
    expect(screen.getAllByRole('button', { name: /카페·간식/ })).toHaveLength(2);
  });

  it('shows the 0-ledger notice for a day without ledgers', () => {
    setup({ query: { month: '2026-12', date: '2026-12-11' }, ledgers: day([]) });

    expect(screen.getAllByText('이 날은 거래가 없습니다.')).toHaveLength(2);
    expect(screen.getAllByText('지출 0원 · 0건')).toHaveLength(2);
  });
});

describe('LedgerCalendarView more (H6, over 100 ledgers)', () => {
  it('fetches the next page of the day in the browser and lists it for both layouts', async () => {
    vi.mocked(getLedgerDayPage).mockResolvedValue({
      items: [ledger(3, '쇼핑')],
      page: 1,
      size: 100,
      totalElements: 101,
      totalPages: 2,
    });
    setup({ ledgers: day([BUS, COFFEE], 2, 101) });
    expect(screen.getAllByText('101건 중 2건 표시 중')).toHaveLength(2);

    fireEvent.click(screen.getAllByRole('button', { name: '더 보기' })[0]);

    await waitFor(() => expect(screen.getAllByRole('button', { name: /쇼핑/ })).toHaveLength(2));
    expect(getLedgerDayPage).toHaveBeenCalledTimes(1);
    expect(getLedgerDayPage).toHaveBeenCalledWith('2026-12-09', 1);
    expect(screen.queryByRole('button', { name: '더 보기' })).toBeNull();
  });
});

describe('LedgerCalendarView popups (H7, Q8)', () => {
  it('opens the create popup with the selected date from the header button', () => {
    setup();

    fireEvent.click(screen.getAllByRole('button', { name: '거래 등록' })[0]);

    expect(popup()?.getAttribute('data-mode')).toBe('create');
    expect(popup()?.getAttribute('data-initial-date')).toBe('2026-12-09');
    expect(popup()?.getAttribute('data-today')).toBe('2026-12-17');
  });

  it('opens the create popup with the selected date from the floating button', () => {
    setup();

    fireEvent.click(screen.getAllByRole('button', { name: '거래 등록' })[1]);

    expect(popup()?.getAttribute('data-initial-date')).toBe('2026-12-09');
  });

  it('opens the create popup with the selected date from the add card of the list', () => {
    setup({ query: { month: '2026-12', date: '2026-12-10' }, ledgers: day([]) });

    fireEvent.click(screen.getAllByRole('button', { name: '거래 추가' })[0]);

    expect(popup()?.getAttribute('data-mode')).toBe('create');
    expect(popup()?.getAttribute('data-initial-date')).toBe('2026-12-10');
  });

  it('opens the edit popup for the chosen ledger', () => {
    setup();

    fireEvent.click(screen.getAllByRole('button', { name: /카페·간식/ })[0]);

    expect(popup()?.getAttribute('data-mode')).toBe('edit');
    expect(popup()?.getAttribute('data-ledger-id')).toBe('2');
  });

  it('closes the popup when it asks to close', () => {
    setup();
    fireEvent.click(screen.getAllByRole('button', { name: '거래 등록' })[0]);

    fireEvent.click(screen.getByRole('button', { name: 'mock-close' }));

    expect(popup()).toBeNull();
  });

  it('renders no popup until one is opened', () => {
    setup();

    expect(popup()).toBeNull();
  });
});

describe('LedgerCalendarView saved toast (F6, F12, Q9)', () => {
  const save = () => {
    fireEvent.click(screen.getAllByRole('button', { name: '거래 등록' })[0]);
    fireEvent.click(screen.getByRole('button', { name: 'mock-save' }));
  };

  it('shows no toast when the saved ledger is on the selected date', () => {
    SAVED = ledger(9, '교통', '2026-12-09');
    setup();

    save();

    expect(popup()).toBeNull();
    expect(screen.getByRole('status').textContent).toBe('');
  });

  it('shows a toast with a link to the saved day when it is another day', () => {
    SAVED = ledger(9, '교통', '2026-12-20');
    setup();

    save();

    const status = screen.getByRole('status');
    expect(status.textContent).toContain('12월 20일에 저장했습니다');
    expect(within(status).getByRole('link', { name: '보기' }).getAttribute('href')).toBe(
      '/calendar?month=2026-12&date=2026-12-20',
    );
  });

  it('shows a toast for another month', () => {
    SAVED = ledger(9, '교통', '2026-11-30');
    setup();

    save();

    const status = screen.getByRole('status');
    expect(status.textContent).toContain('11월 30일에 저장했습니다');
    expect(within(status).getByRole('link', { name: '보기' }).getAttribute('href')).toBe(
      '/calendar?month=2026-11&date=2026-11-30',
    );
  });

  it('shows the year for another year', () => {
    SAVED = ledger(9, '교통', '2027-01-05');
    setup();

    save();

    expect(screen.getByRole('status').textContent).toContain('2027년 1월 5일에 저장했습니다');
  });

  it('closes the toast with its close button', () => {
    SAVED = ledger(9, '교통', '2026-12-20');
    setup();
    save();

    fireEvent.click(screen.getByRole('button', { name: '닫기' }));

    expect(screen.getByRole('status').textContent).toBe('');
  });

  it('shows no toast after a delete', () => {
    setup();
    fireEvent.click(screen.getAllByRole('button', { name: /카페·간식/ })[0]);

    fireEvent.click(screen.getByRole('button', { name: 'mock-delete' }));

    expect(popup()).toBeNull();
    expect(screen.getByRole('status').textContent).toBe('');
  });

  it('removes the toast by itself after 5 seconds', () => {
    vi.useFakeTimers();
    SAVED = ledger(9, '교통', '2026-12-20');
    setup();
    save();

    act(() => {
      vi.advanceTimersByTime(5000);
    });

    expect(screen.getByRole('status').textContent).toBe('');
    vi.useRealTimers();
  });
});

describe('LedgerCalendarView bottom panel (H12)', () => {
  it('has an expand button with its state for the mobile panel', () => {
    setup();

    expect(screen.getByRole('button', { name: '거래 목록 펼치기' }).getAttribute('aria-expanded')).toBe('false');
  });
});
