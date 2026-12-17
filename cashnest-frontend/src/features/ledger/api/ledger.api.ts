import { api } from '@/shared/api/client';
import type { SuccessResponse } from '@/shared/api/types';
import type { LedgerRequest, LedgerResponse } from '../types/ledger.types';

export async function createLedger(request: LedgerRequest): Promise<LedgerResponse> {
  const response = await api.post<SuccessResponse<LedgerResponse>>('/api/ledgers', request);
  return response.data.data;
}

export async function updateLedger(id: number, request: LedgerRequest): Promise<LedgerResponse> {
  const response = await api.put<SuccessResponse<LedgerResponse>>(`/api/ledgers/${id}`, request);
  return response.data.data;
}

export async function deleteLedger(id: number): Promise<void> {
  await api.delete(`/api/ledgers/${id}`); // 204
}
