'use client';

import type { PageResult } from '@/shared/api/types';
import type { ServerResult } from '@/shared/api/server';
import type { CategoryOption, LedgerResponse, LedgerSearch } from '../types/ledger.types';

export interface LedgerSearchProps {
  condition: LedgerSearch;
  categories: CategoryOption[];
  ledgers: ServerResult<PageResult<LedgerResponse>>;
}

export function LedgerSearchView(props: LedgerSearchProps) {
  void props;
  return null;
}
