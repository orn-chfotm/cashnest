import { beforeEach, describe, expect, it, vi } from 'vitest';
import { api } from '@/shared/api/client';
import { createCategory, deleteCategory, getLedgerCount, listCategories, updateCategory } from './category.api';

vi.mock('@/shared/api/client', () => ({ api: { get: vi.fn(), post: vi.fn(), put: vi.fn(), delete: vi.fn() } }));

const category = { id: 5, type: 'EXPENSE' as const, name: 'delivery', color: '#EF4444', icon: 'PIZZA' as const };

describe('category api', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('createCategory posts the request to /api/categories and returns the unwrapped category', async () => {
    vi.mocked(api.post).mockResolvedValue({ status: 201, data: { data: category } });
    const request = { type: 'EXPENSE' as const, name: 'delivery', color: '#EF4444', icon: 'PIZZA' as const };

    await expect(createCategory(request)).resolves.toEqual(category);

    expect(api.post).toHaveBeenCalledWith('/api/categories', request);
  });

  it('updateCategory puts name, color and icon to /api/categories/{id} and returns the unwrapped category', async () => {
    vi.mocked(api.put).mockResolvedValue({ status: 200, data: { data: category } });
    const request = { name: 'delivery', color: '#EF4444', icon: 'PIZZA' as const };

    await expect(updateCategory(5, request)).resolves.toEqual(category);

    expect(api.put).toHaveBeenCalledWith('/api/categories/5', request);
  });

  it('deleteCategory sends DELETE to /api/categories/{id} without a query', async () => {
    vi.mocked(api.delete).mockResolvedValue({ status: 204, data: '' });

    await expect(deleteCategory(5)).resolves.toBeUndefined();

    expect(api.delete).toHaveBeenCalledWith('/api/categories/5');
  });

  it('deleteCategory adds ledgerAction=MOVE and targetCategoryId to the query (X4)', async () => {
    vi.mocked(api.delete).mockResolvedValue({ status: 204, data: '' });

    await deleteCategory(5, { ledgerAction: 'MOVE', targetCategoryId: 7 });

    expect(api.delete).toHaveBeenCalledWith('/api/categories/5?ledgerAction=MOVE&targetCategoryId=7');
  });

  it('deleteCategory adds only ledgerAction=DELETE for a delete-with-ledgers request (X4)', async () => {
    vi.mocked(api.delete).mockResolvedValue({ status: 204, data: '' });

    await deleteCategory(5, { ledgerAction: 'DELETE' });

    expect(api.delete).toHaveBeenCalledWith('/api/categories/5?ledgerAction=DELETE');
  });

  it('listCategories gets /api/categories with the type query and returns the unwrapped list (P1)', async () => {
    vi.mocked(api.get).mockResolvedValue({ status: 200, data: { data: [category] } });

    await expect(listCategories('EXPENSE')).resolves.toEqual([category]);

    expect(api.get).toHaveBeenCalledWith('/api/categories', { params: { type: 'EXPENSE' } });
  });

  it('getLedgerCount gets /api/categories/{id}/ledger-count and returns the unwrapped data (X2)', async () => {
    vi.mocked(api.get).mockResolvedValue({ status: 200, data: { data: { ledgerCount: 30 } } });

    await expect(getLedgerCount(5)).resolves.toEqual({ ledgerCount: 30 });

    expect(api.get).toHaveBeenCalledWith('/api/categories/5/ledger-count');
  });
});
