import type { LedgerResponse, LedgerSearch, LedgerType } from '../types/ledger.types';
import { formatDateHeading } from './seoulDate';

type SearchParams = Record<string, string | string[] | undefined>;

const first = (value: string | string[] | undefined) => (Array.isArray(value) ? value[0] : value);

function text(value: string | string[] | undefined): string | undefined {
  const trimmed = first(value)?.trim();
  return trimmed ? trimmed : undefined;
}

function positiveInteger(value: string | string[] | undefined): number | undefined {
  const raw = first(value);
  return raw !== undefined && /^[1-9]\d*$/.test(raw) ? Number(raw) : undefined;
}

// URL searchParams -> 검색 조건. 값을 BE 기준으로 검증하지 않는다(BE가 `details`와 함께 400으로 응답한다).
export function parseLedgerSearch(params: SearchParams): LedgerSearch {
  const type = first(params.type);
  const page = first(params.page);
  const condition: LedgerSearch = { page: page !== undefined && /^\d+$/.test(page) ? Number(page) : 0 };

  const from = text(params.from);
  const to = text(params.to);
  const keyword = text(params.keyword);
  const categoryId = positiveInteger(params.categoryId);
  const tagId = positiveInteger(params.tagId);

  if (from) condition.from = from;
  if (to) condition.to = to;
  if (type === 'INCOME' || type === 'EXPENSE') condition.type = type as LedgerType;
  if (categoryId) condition.categoryId = categoryId;
  if (tagId) condition.tagId = tagId;
  if (keyword) condition.keyword = keyword;
  return condition;
}

// 검색 조건 -> 쿼리 문자열. 값이 있는 것만 넣고, page는 0보다 클 때만 넣는다. %와 _는 url 인코딩만 한다.
export function toSearchQuery(condition: LedgerSearch): string {
  const query = new URLSearchParams();
  if (condition.from) query.set('from', condition.from);
  if (condition.to) query.set('to', condition.to);
  if (condition.type) query.set('type', condition.type);
  if (condition.categoryId) query.set('categoryId', String(condition.categoryId));
  if (condition.tagId) query.set('tagId', String(condition.tagId));
  if (condition.keyword) query.set('keyword', condition.keyword);
  if (condition.page > 0) query.set('page', String(condition.page));
  if (condition.size) query.set('size', String(condition.size));
  return query.toString();
}

export function toSearchHref(condition: LedgerSearch): string {
  const query = toSearchQuery(condition);
  return query ? `/ledgers?${query}` : '/ledgers';
}

export interface LedgerDayGroup {
  date: string;
  heading: string; // '12월 14일 (월)'
  items: LedgerResponse[];
}

// 현재 페이지의 항목만 처음 나온 순서대로 묶는다 (V6)
export function groupLedgersByDate(items: LedgerResponse[]): LedgerDayGroup[] {
  const groups = new Map<string, LedgerDayGroup>();
  items.forEach((item) => {
    const group = groups.get(item.ledgerDate);
    if (group) {
      group.items.push(item);
    } else {
      groups.set(item.ledgerDate, { date: item.ledgerDate, heading: formatDateHeading(item.ledgerDate), items: [item] });
    }
  });
  return [...groups.values()];
}
