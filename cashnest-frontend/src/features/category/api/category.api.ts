import { api } from '@/shared/api/client';
import type { SuccessResponse } from '@/shared/api/types';
import type {
  Category,
  CategoryCreateRequest,
  CategoryDeleteOptions,
  CategoryType,
  CategoryUpdateRequest,
  LedgerCount,
} from '../types/category.types';

export async function createCategory(request: CategoryCreateRequest): Promise<Category> {
  const response = await api.post<SuccessResponse<Category>>('/api/categories', request);
  return response.data.data;
}

// Browser lookup for the ledger popup's category step (the pages load their lists on the server)
export async function listCategories(type: CategoryType): Promise<Category[]> {
  const response = await api.get<SuccessResponse<Category[]>>('/api/categories', { params: { type } });
  return response.data.data;
}

export async function updateCategory(id: number, request: CategoryUpdateRequest): Promise<Category> {
  const response = await api.put<SuccessResponse<Category>>(`/api/categories/${id}`, request);
  return response.data.data;
}

export async function getLedgerCount(id: number): Promise<LedgerCount> {
  const response = await api.get<SuccessResponse<LedgerCount>>(`/api/categories/${id}/ledger-count`);
  return response.data.data;
}

// Without options the request has no query (backward compatible with the existing callers)
export async function deleteCategory(id: number, options?: CategoryDeleteOptions): Promise<void> {
  const query = new URLSearchParams();
  if (options?.ledgerAction) {
    query.set('ledgerAction', options.ledgerAction);
  }
  if (options?.targetCategoryId !== undefined) {
    query.set('targetCategoryId', String(options.targetCategoryId));
  }
  const suffix = query.size > 0 ? `?${query.toString()}` : '';
  await api.delete(`/api/categories/${id}${suffix}`); // 204
}
