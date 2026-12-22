import { api } from '@/shared/api/client';
import type { SuccessResponse } from '@/shared/api/types';
import type { TagSuggestion } from '../types/ledger.types';

// 자동완성: 호출하는 쪽이 signal로 이전 요청을 취소한다 (data/02 규칙 4)
export async function searchTags(keyword: string, signal?: AbortSignal): Promise<TagSuggestion[]> {
  const response = await api.get<SuccessResponse<TagSuggestion[]>>('/api/tags', { params: { keyword }, signal });
  return response.data.data;
}
