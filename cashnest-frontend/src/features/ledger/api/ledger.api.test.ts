import { beforeEach, describe, expect, it, vi } from 'vitest';
import { api } from '@/shared/api/client';
import { createLedger, deleteLedger, updateLedger } from './ledger.api';

vi.mock('@/shared/api/client', () => ({ api: { post: vi.fn(), put: vi.fn(), delete: vi.fn() } }));

const request = {
  type: 'EXPENSE' as const,
  categoryId: 1,
  amount: 12000,
  ledgerDate: '2026-12-01',
  memo: '점심',
  paymentMethod: '카드',
  tags: ['점심'],
};
const ledger = {
  id: 10,
  type: 'EXPENSE' as const,
  amount: 12000,
  ledgerDate: '2026-12-01',
  categoryId: 1,
  categoryName: '식비',
  categoryColor: '#F97316',
  categoryIcon: 'UTENSILS',
  memo: '점심',
  paymentMethod: '카드',
  tags: [{ id: 3, name: '점심' }],
};

describe('ledger api', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('createLedger posts to /api/ledgers and returns the unwrapped ledger', async () => {
    vi.mocked(api.post).mockResolvedValue({ status: 201, data: { data: ledger } });

    await expect(createLedger(request)).resolves.toEqual(ledger);

    expect(api.post).toHaveBeenCalledWith('/api/ledgers', request);
  });

  it('updateLedger puts to /api/ledgers/{id} and returns the unwrapped ledger', async () => {
    vi.mocked(api.put).mockResolvedValue({ status: 200, data: { data: ledger } });

    await expect(updateLedger(10, request)).resolves.toEqual(ledger);

    expect(api.put).toHaveBeenCalledWith('/api/ledgers/10', request);
  });

  it('deleteLedger sends DELETE to /api/ledgers/{id}', async () => {
    vi.mocked(api.delete).mockResolvedValue({ status: 204, data: '' });

    await expect(deleteLedger(10)).resolves.toBeUndefined();

    expect(api.delete).toHaveBeenCalledWith('/api/ledgers/10');
  });
});
