import { api } from '@/shared/api/client';
import type { PageResult, SuccessResponse } from '@/shared/api/types';
import { DAY_PAGE_SIZE } from '../lib/calendar';
import type { LedgerResponse } from '../types/ledger.types';

// Home date list over 100 ledgers (H6): the browser fetches the next page of the selected day.
export async function getLedgerDayPage(date: string, page: number): Promise<PageResult<LedgerResponse>> {
  const response = await api.get<SuccessResponse<PageResult<LedgerResponse>>>('/api/ledgers', {
    params: { from: date, to: date, size: DAY_PAGE_SIZE, page },
  });
  return response.data.data;
}
