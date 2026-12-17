import 'server-only';
import { serverGet, type ServerResult } from '@/shared/api/server';
import type { Category, CategoryType } from '../types/category.types';

export async function getCategories(type?: CategoryType): Promise<ServerResult<Category[]>> {
  return serverGet<Category[]>(type ? `/api/categories?type=${type}` : '/api/categories');
}
