import { api } from '@/shared/api/client';
import type { SuccessResponse } from '@/shared/api/types';
import type { TagSuggestion } from '../types/ledger.types';

// Autocomplete: the caller aborts the previous request with the signal (data/02 rule 4)
export async function searchTags(keyword: string, signal?: AbortSignal): Promise<TagSuggestion[]> {
  const response = await api.get<SuccessResponse<TagSuggestion[]>>('/api/tags', { params: { keyword }, signal });
  return response.data.data;
}
