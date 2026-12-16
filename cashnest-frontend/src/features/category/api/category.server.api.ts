import 'server-only';
import type { ServerResult } from '@/shared/api/server';
import type { Category, CategoryType } from '../types/category.types';

export async function getCategories(type?: CategoryType): Promise<ServerResult<Category[]>> {
  void type;
  throw new Error('not implemented');
}
