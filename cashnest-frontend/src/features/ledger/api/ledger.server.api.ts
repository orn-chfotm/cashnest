import 'server-only';
import type { PageResult } from '@/shared/api/types';
import { serverGet, type ServerResult } from '@/shared/api/server';
import { toSearchQuery } from '../lib/ledgerSearch';
import type {
  CalendarQuery,
  DailySummaryResponse,
  LedgerResponse,
  LedgerSearch,
} from '../types/ledger.types';

export function searchLedgers(condition: LedgerSearch): Promise<ServerResult<PageResult<LedgerResponse>>> {
  const query = toSearchQuery(condition);
  return serverGet<PageResult<LedgerResponse>>(query ? `/api/ledgers?${query}` : '/api/ledgers');
}

// Home calendar: always sends yearMonth explicitly (H1)
export function getLedgerCalendar(query: CalendarQuery): Promise<ServerResult<DailySummaryResponse>> {
  return serverGet<DailySummaryResponse>(`/api/statistics/daily-summary?yearMonth=${query.month}`);
}
