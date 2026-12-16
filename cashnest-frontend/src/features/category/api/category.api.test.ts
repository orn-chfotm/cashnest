import { beforeEach, describe, expect, it, vi } from 'vitest';
import { api } from '@/shared/api/client';
import { createCategory, deleteCategory, updateCategory } from './category.api';

vi.mock('@/shared/api/client', () => ({ api: { post: vi.fn(), put: vi.fn(), delete: vi.fn() } }));

const category = { id: 5, type: 'EXPENSE' as const, name: 'delivery', color: 'RED' as const, icon: 'PIZZA' as const };

describe('category api', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('createCategory posts the request to /api/categories and returns the unwrapped category', async () => {
    vi.mocked(api.post).mockResolvedValue({ status: 201, data: { data: category } });
    const request = { type: 'EXPENSE' as const, name: 'delivery', color: 'RED' as const, icon: 'PIZZA' as const };

    await expect(createCategory(request)).resolves.toEqual(category);

    expect(api.post).toHaveBeenCalledWith('/api/categories', request);
  });

  it('updateCategory puts name, color and icon to /api/categories/{id} and returns the unwrapped category', async () => {
    vi.mocked(api.put).mockResolvedValue({ status: 200, data: { data: category } });
    const request = { name: 'delivery', color: 'RED' as const, icon: 'PIZZA' as const };

    await expect(updateCategory(5, request)).resolves.toEqual(category);

    expect(api.put).toHaveBeenCalledWith('/api/categories/5', request);
  });

  it('deleteCategory sends DELETE to /api/categories/{id} without a query', async () => {
    vi.mocked(api.delete).mockResolvedValue({ status: 204, data: '' });

    await expect(deleteCategory(5)).resolves.toBeUndefined();

    expect(api.delete).toHaveBeenCalledWith('/api/categories/5');
  });
});
