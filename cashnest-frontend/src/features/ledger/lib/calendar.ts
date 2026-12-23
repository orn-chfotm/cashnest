import type { CalendarQuery, DailySummaryItem, DailySummaryResponse } from '../types/ledger.types';
import { daysInMonth, getSeoulMonth, getSeoulToday, isValidDate, weekdayOf } from './seoulDate';

const MIN_MONTH = '2000-01';
const MAX_MONTH = '2099-12';
const MONTH_PATTERN = /^\d{4}-(0[1-9]|1[0-2])$/;

// 홈 날짜 목록의 페이지 크기: 첫 페이지는 서버에서, 다음 페이지는 브라우저에서 조회한다 (H6)
export const DAY_PAGE_SIZE = 100;

type SearchParams = Record<string, string | string[] | undefined>;

const first = (value: string | string[] | undefined) => (Array.isArray(value) ? value[0] : value);

const isMonthInRange = (month: string) => month >= MIN_MONTH && month <= MAX_MONTH;

// 다른 달은 1일, 이번 달은 오늘 (Q11)
function selectedDateOf(month: string, today: string): string {
  return month === today.slice(0, 7) ? today : `${month}-01`;
}

// 홈 url -> 월과 선택한 날짜. 잘못된 값은 예외를 던지지 않고 처음 진입한 것처럼 연다 (H2).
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

// 이전·다음 달. 버튼이 비활성인 곳(2000-01 / 2099-12)은 null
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
  cells: (string | null)[]; // 7 * weekCount 칸, null = 빈 칸
}

// 일요일 시작 격자: 1일 앞의 빈 칸 수 = 1일의 요일 번호 (Q13)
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

// 하루의 daily-summary 항목 -> 칸의 금액과 모바일 점 (H4, Q14). 항목이 없으면 점 없음, 0원.
export function getDayMarks(items: DailySummaryItem[], date: string): DayMarks {
  const item = items.find((candidate) => candidate.date === date);
  const income = item?.income ?? 0;
  const expense = item?.expense ?? 0;
  return { income, expense, count: item?.count ?? 0, hasIncomeDot: income > 0, hasExpenseDot: expense > 0 };
}

export function getMonthTotals(summary: Pick<DailySummaryResponse, 'income' | 'expense'>) {
  return { income: summary.income, expense: summary.expense, balance: summary.income - summary.expense };
}
