'use client';

import type { PageResult } from '@/shared/api/types';
import type { LedgerResponse } from '../types/ledger.types';

interface UseDayLedgersOptions {
  date: string;
  resetKey: number; // changes after a save or delete: the extra pages are dropped
  first: PageResult<LedgerResponse>; // page 0 from the server
}

// Minimal skeleton (red step): the behaviour is added in the green commit.
export function useDayLedgers({ first }: UseDayLedgersOptions) {
  return {
    items: [] as LedgerResponse[],
    totalElements: first.totalElements,
    hasMore: false,
    loadMore: async () => {},
    isPending: false,
  };
}
