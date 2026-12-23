import { beforeEach, describe, expect, it, vi } from 'vitest';
import { api } from '@/shared/api/client';
import { searchTags } from './tag.api';

vi.mock('@/shared/api/client', () => ({ api: { get: vi.fn() } }));

const tags = [{ id: 3, name: '점심', usageCount: 12, lastUsedAt: '2026-12-14T03:30:00Z' }];

describe('searchTags (T2)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('gets /api/tags with the keyword and the abort signal, returning the unwrapped list', async () => {
    vi.mocked(api.get).mockResolvedValue({ status: 200, data: { data: tags } });
    const controller = new AbortController();

    await expect(searchTags('점', controller.signal)).resolves.toEqual(tags);

    expect(api.get).toHaveBeenCalledWith('/api/tags', { params: { keyword: '점' }, signal: controller.signal });
  });
});
