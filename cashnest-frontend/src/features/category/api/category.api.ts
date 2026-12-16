import type { Category, CategoryCreateRequest, CategoryUpdateRequest } from '../types/category.types';

export async function createCategory(request: CategoryCreateRequest): Promise<Category> {
  void request;
  throw new Error('not implemented');
}

export async function updateCategory(id: number, request: CategoryUpdateRequest): Promise<Category> {
  void id;
  void request;
  throw new Error('not implemented');
}

export async function deleteCategory(id: number): Promise<void> {
  void id;
  throw new Error('not implemented');
}
