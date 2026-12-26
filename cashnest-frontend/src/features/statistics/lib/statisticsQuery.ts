import type { StatisticsMonths, StatisticsQuery } from '../types/statistics.types';

type SearchParams = Record<string, string | string[] | undefined>;

const MONTH_PATTERN = /^\d{4}-(0[1-9]|1[0-2])$/;
const MIN_MONTH = '2000-01';
const MAX_MONTH = '2099-12';
const KST_OFFSET_MS = 9 * 60 * 60 * 1000;

const first = (value: string | string[] | undefined) => (Array.isArray(value) ? value[0] : value);
const isMonthInRange = (month: string) => month >= MIN_MONTH && month <= MAX_MONTH;

// Asia/Seoul은 DST가 없어(UTC+9 고정) 라이브러리 없이 이번 달을 구할 수 있다.
function getSeoulMonth(now: Date): string {
  return new Date(now.getTime() + KST_OFFSET_MS).toISOString().slice(0, 7);
}

/**
 * URL searchParams -> 통계 화면 조건.
 * month가 없거나 형식 오류·범위(2000-01~2099-12) 밖이면 이번 달(Asia/Seoul), months는 6·12만 허용하고 그 밖은 6.
 */
export function parseStatisticsQuery(params: SearchParams, now: Date = new Date()): StatisticsQuery {
  const month = first(params.month);
  const months = first(params.months);
  return {
    month: month && MONTH_PATTERN.test(month) && isMonthInRange(month) ? month : getSeoulMonth(now),
    months: months === '12' ? 12 : 6,
  };
}

function shiftMonth(month: string, delta: number): string | null {
  const [year, monthNumber] = month.split('-').map(Number);
  const index = year * 12 + (monthNumber - 1) + delta;
  const shifted = `${String(Math.floor(index / 12)).padStart(4, '0')}-${String((index % 12) + 1).padStart(2, '0')}`;
  return isMonthInRange(shifted) ? shifted : null;
}

/** 이전·다음 달. 범위(2000-01~2099-12) 밖이면 null */
export function getAdjacentMonths(month: string): { prev: string | null; next: string | null } {
  return { prev: shiftMonth(month, -1), next: shiftMonth(month, 1) };
}

/** 월 이동. months는 유지한다. 이동할 수 없으면 null */
export function moveMonth(query: StatisticsQuery, delta: -1 | 1): StatisticsQuery | null {
  const moved = shiftMonth(query.month, delta);
  return moved ? { ...query, month: moved } : null;
}

/** 기간 전환. month는 유지한다. */
export function withMonths(query: StatisticsQuery, months: StatisticsMonths): StatisticsQuery {
  return { ...query, months };
}

/** 조건 -> 쿼리 문자열 (`month=2026-12&months=6`) */
export function toStatisticsQuery(query: StatisticsQuery): string {
  return `month=${query.month}&months=${query.months}`;
}
