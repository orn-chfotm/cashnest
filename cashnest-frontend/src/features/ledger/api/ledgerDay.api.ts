import { api } from '@/shared/api/client';
import type { PageResult, SuccessResponse } from '@/shared/api/types';
import { DAY_PAGE_SIZE } from '../lib/calendar';
import type { LedgerResponse } from '../types/ledger.types';

// 거래가 100건을 넘는 홈 날짜 목록(H6): 브라우저가 선택한 날짜의 다음 페이지를 조회한다.
export async function getLedgerDayPage(date: string, page: number): Promise<PageResult<LedgerResponse>> {
  const response = await api.get<SuccessResponse<PageResult<LedgerResponse>>>('/api/ledgers', {
    params: { from: date, to: date, size: DAY_PAGE_SIZE, page },
  });
  return response.data.data;
}
