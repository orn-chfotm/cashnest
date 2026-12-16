import { api } from '@/shared/api/client';
import type { SuccessResponse } from '@/shared/api/types';
import type { Category, CategoryCreateRequest, CategoryUpdateRequest } from '../types/category.types';

export async function createCategory(request: CategoryCreateRequest): Promise<Category> {
  const response = await api.post<SuccessResponse<Category>>('/api/categories', request);
  return response.data.data;
}

export async function updateCategory(id: number, request: CategoryUpdateRequest): Promise<Category> {
  const response = await api.put<SuccessResponse<Category>>(`/api/categories/${id}`, request);
  return response.data.data;
}

export async function deleteCategory(id: number): Promise<void> {
  await api.delete(`/api/categories/${id}`); // 204
}
