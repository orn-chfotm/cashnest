import type { CalendarQuery, DailySummaryItem, DailySummaryResponse } from '../types/ledger.types';
import { daysInMonth, getSeoulMonth, getSeoulToday, isValidDate, weekdayOf } from './seoulDate';

const MIN_MONTH = '2000-01';
const MAX_MONTH = '2099-12';
const MONTH_PATTERN = /^\d{4}-(0[1-9]|1[0-2])$/;

// Page size of the home date list: the first page from the server and the next ones from the browser (H6)
export const DAY_PAGE_SIZE = 100;

type SearchParams = Record<string, string | string[] | undefined>;

const first = (value: string | string[] | undefined) => (Array.isArray(value) ? value[0] : value);

const isMonthInRange = (month: string) => month >= MIN_MONTH && month <= MAX_MONTH;

// First day of another month, today for the current month (Q11)
function selectedDateOf(month: string, today: string): string {
  return month === today.slice(0, 7) ? today : `${month}-01`;
}

// Home url -> month and selected date. An invalid value never throws: it opens like the first entry (H2).
export function parseCalendarQuery(params: SearchParams, now: Date = new Date()): CalendarQuery {
  const today = getSeoulToday(now);
  const initial = { month: getSeoulMonth(now), date: today };
  const month = first(params.month);
  const date = first(params.date);

  if (!month || !MONTH_PATTERN.test(month) || !isMonthInRange(month)) {
    return initial;
  }
  if (date === undefined) {
    return { month, date: selectedDateOf(month, today) };
  }
  if (!isValidDate(date) || date.slice(0, 7) !== month) {
    return initial;
  }
  return { month, date };
}

function shiftMonth(month: string, delta: number): string | null {
  const [year, monthNumber] = month.split('-').map(Number);
  const index = year * 12 + (monthNumber - 1) + delta;
  const shifted = `${String(Math.floor(index / 12)).padStart(4, '0')}-${String((index % 12) + 1).padStart(2, '0')}`;
  return isMonthInRange(shifted) ? shifted : null;
}

// prev/next month, null where the button is disabled (2000-01 / 2099-12)
export function getAdjacentMonths(month: string): { prev: string | null; next: string | null } {
  return { prev: shiftMonth(month, -1), next: shiftMonth(month, 1) };
}

export function moveMonth(month: string, delta: -1 | 1, today: string): CalendarQuery | null {
  const moved = shiftMonth(month, delta);
  return moved ? { month: moved, date: selectedDateOf(moved, today) } : null;
}

export function toCalendarHref(query: CalendarQuery): string {
  return `/calendar?month=${query.month}&date=${query.date}`;
}

export interface MonthGrid {
  leadingBlanks: number;
  daysInMonth: number;
  weekCount: number;
  cells: (string | null)[]; // 7 * weekCount cells, null = blank
}

// Sunday-first grid: blanks before the 1st = weekday number of the 1st (Q13)
export function buildMonthGrid(month: string): MonthGrid {
  const leadingBlanks = weekdayOf(`${month}-01`);
  const days = daysInMonth(month);
  const weekCount = Math.ceil((leadingBlanks + days) / 7);
  const cells: (string | null)[] = Array.from({ length: weekCount * 7 }, (_, index) => {
    const day = index - leadingBlanks + 1;
    return day >= 1 && day <= days ? `${month}-${String(day).padStart(2, '0')}` : null;
  });
  return { leadingBlanks, daysInMonth: days, weekCount, cells };
}

export interface DayMarks {
  income: number;
  expense: number;
  count: number;
  hasIncomeDot: boolean;
  hasExpenseDot: boolean;
}

// daily-summary item of one day -> cell amounts and mobile dots (H4, Q14). No item = no dot, 0 won.
export function getDayMarks(items: DailySummaryItem[], date: string): DayMarks {
  const item = items.find((candidate) => candidate.date === date);
  const income = item?.income ?? 0;
  const expense = item?.expense ?? 0;
  return { income, expense, count: item?.count ?? 0, hasIncomeDot: income > 0, hasExpenseDot: expense > 0 };
}

export function getMonthTotals(summary: Pick<DailySummaryResponse, 'income' | 'expense'>) {
  return { income: summary.income, expense: summary.expense, balance: summary.income - summary.expense };
}
