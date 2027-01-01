import { beforeEach, describe, expect, it, vi } from 'vitest';
import { serverGet } from '@/shared/api/server';
import { getAiUsages, getUploadDetail, getUploads } from './upload.server.api';

vi.mock('server-only', () => ({}));
vi.mock('@/shared/api/server', () => ({ serverGet: vi.fn() }));

const result = { ok: true as const, data: [] };

describe('upload server api', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(serverGet).mockResolvedValue(result);
  });

  it('getUploads gets /api/uploads', async () => {
    await expect(getUploads()).resolves.toBe(result);

    expect(serverGet).toHaveBeenCalledWith('/api/uploads');
  });

  it('getUploadDetail gets /api/uploads/{id}', async () => {
    await expect(getUploadDetail(5)).resolves.toBe(result);

    expect(serverGet).toHaveBeenCalledWith('/api/uploads/5');
  });

  it('getAiUsages gets /api/ai/usages', async () => {
    await expect(getAiUsages()).resolves.toBe(result);

    expect(serverGet).toHaveBeenCalledWith('/api/ai/usages');
  });
});
