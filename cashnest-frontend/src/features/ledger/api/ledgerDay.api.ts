import type { PageResult } from '@/shared/api/types';
import type { LedgerResponse } from '../types/ledger.types';

// Minimal skeleton (red step): the request is added in the green commit.
export async function getLedgerDayPage(_date: string, _page: number): Promise<PageResult<LedgerResponse>> {
  return { items: [], page: 0, size: 0, totalElements: 0, totalPages: 0 };
}
