'use client';

import { useEffect, useRef, useState } from 'react';
import type { PageResult } from '@/shared/api/types';
import { useRequest } from '@/shared/hooks/useRequest';
import { getLedgerDayPage } from '../api/ledgerDay.api';
import type { LedgerResponse } from '../types/ledger.types';

interface UseDayLedgersOptions {
  date: string;
  resetKey: number; // changes after a save or delete: the extra pages are dropped
  first: PageResult<LedgerResponse>; // page 0 from the server
}

interface ExtraPages {
  key: string; // the date and reset key the pages were fetched for
  items: LedgerResponse[];
  last: PageResult<LedgerResponse> | null;
}

// Home date list over 100 ledgers (H6): page 0 comes from the server, the next pages are fetched
// in the browser on request. Pages fetched for another date or before a save are ignored.
export function useDayLedgers({ date, resetKey, first }: UseDayLedgersOptions) {
  const key = `${date}:${resetKey}`;
  const [extra, setExtra] = useState<ExtraPages>({ key, items: [], last: null });
  const currentKey = useRef(key);
  const { run, isPending } = useRequest();

  useEffect(() => {
    currentKey.current = key;
  }, [key]);

  const items = extra.key === key ? extra.items : [];
  const last = (extra.key === key ? extra.last : null) ?? first;
  const hasMore = last.page + 1 < last.totalPages;

  const loadMore = () =>
    run(async () => {
      const next = await getLedgerDayPage(date, last.page + 1);
      if (currentKey.current !== key) {
        return; // the date or the list changed while the request was running
      }
      setExtra({ key, items: [...items, ...next.items], last: next });
    });

  return {
    items: [...first.items, ...items],
    totalElements: last.totalElements,
    hasMore,
    loadMore,
    isPending,
  };
}
