'use client';

import { useEffect, useRef, useState } from 'react';
import type { PageResult } from '@/shared/api/types';
import { useRequest } from '@/shared/hooks/useRequest';
import { getLedgerDayPage } from '../api/ledgerDay.api';
import type { LedgerResponse } from '../types/ledger.types';

interface UseDayLedgersOptions {
  date: string;
  resetKey: number; // 저장이나 삭제 뒤 바뀐다: 추가로 불러온 페이지를 버린다
  first: PageResult<LedgerResponse>; // 서버에서 받은 0번 페이지
}

interface ExtraPages {
  key: string; // 페이지를 조회한 날짜와 reset key
  items: LedgerResponse[];
  last: PageResult<LedgerResponse> | null;
}

// 거래가 100건을 넘는 홈 날짜 목록(H6): 0번 페이지는 서버에서 오고, 다음 페이지는 요청할 때
// 브라우저에서 조회한다. 다른 날짜나 저장 전에 조회한 페이지는 무시한다.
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
        return; // 요청이 진행되는 동안 날짜나 목록이 바뀌었다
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
