import { AxiosError, type InternalAxiosRequestConfig } from 'axios';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { api } from '@/shared/api/client';
import { DEFAULT_MESSAGE, messageOf } from '@/shared/api/errors';
import type { Upload, UploadSaveItem } from '../types/upload.types';
import {
  cancelUpload,
  createUpload,
  discardUpload,
  downloadUploadTemplate,
  fetchAiUsages,
  fetchUploadDetail,
  fetchUploads,
  saveUpload,
} from './upload.api';

vi.mock('@/shared/api/client', () => ({ api: { get: vi.fn(), post: vi.fn(), delete: vi.fn() } }));

const upload: Upload = {
  id: 5,
  fileName: 'card-12.xlsx',
  sourceType: 'SPREADSHEET',
  status: 'QUEUED',
  failureCode: null,
  candidateCount: null,
  errorCount: null,
  duplicateCount: null,
  duplicateCheck: null,
  createdAt: '2026-12-29T03:00:00Z',
  finishedAt: null,
  expiresAt: null,
};

describe('upload api', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('downloadUploadTemplate gets the file as a blob', async () => {
    const blob = new Blob(['xlsx']);
    vi.mocked(api.get).mockResolvedValue({ status: 200, data: blob });

    await expect(downloadUploadTemplate()).resolves.toBe(blob);

    expect(api.get).toHaveBeenCalledWith('/api/uploads/template', { responseType: 'blob' });
  });

  it('downloadUploadTemplate passes the failure on, and the message is the default one', async () => {
    const config = {} as InternalAxiosRequestConfig;
    const error = new AxiosError('status 500', undefined, config, null, {
      data: new Blob(['{"message":"x"}']),
      status: 500,
      statusText: '',
      headers: {},
      config,
    });
    vi.mocked(api.get).mockRejectedValue(error);

    await expect(downloadUploadTemplate()).rejects.toBe(error);

    expect(messageOf(error)).toBe(DEFAULT_MESSAGE);
  });

  it('createUpload posts the file as FormData without setting Content-Type', async () => {
    vi.mocked(api.post).mockResolvedValue({ status: 201, data: { data: upload } });
    const file = new File(['a,b'], 'card-12.csv');

    await expect(createUpload(file)).resolves.toEqual(upload);

    const [url, body, config] = vi.mocked(api.post).mock.calls[0];
    expect(url).toBe('/api/uploads');
    expect(body).toBeInstanceOf(FormData);
    expect((body as FormData).get('file')).toBe(file);
    expect([...(body as FormData).keys()]).toEqual(['file']);
    expect(config?.headers).toBeUndefined();
  });

  it('fetchUploads gets the list and returns the unwrapped array', async () => {
    vi.mocked(api.get).mockResolvedValue({ status: 200, data: { data: [upload] } });

    await expect(fetchUploads()).resolves.toEqual([upload]);

    const [url, config] = vi.mocked(api.get).mock.calls[0];
    expect(url).toBe('/api/uploads');
    expect(config?._background).toBeUndefined();
  });

  it('fetchUploads passes signal and _background', async () => {
    vi.mocked(api.get).mockResolvedValue({ status: 200, data: { data: [] } });
    const { signal } = new AbortController();

    await expect(fetchUploads({ signal, _background: true })).resolves.toEqual([]);

    expect(api.get).toHaveBeenCalledWith('/api/uploads', { signal, _background: true });
  });

  it('fetchUploadDetail gets /api/uploads/{id}', async () => {
    const detail = { upload, candidates: [] };
    vi.mocked(api.get).mockResolvedValue({ status: 200, data: { data: detail } });

    await expect(fetchUploadDetail(5)).resolves.toEqual(detail);

    expect(api.get).toHaveBeenCalledWith('/api/uploads/5');
  });

  it('cancelUpload posts to /api/uploads/{id}/cancel without a body', async () => {
    vi.mocked(api.post).mockResolvedValue({ status: 204, data: '' });

    await expect(cancelUpload(5)).resolves.toBeUndefined();

    expect(api.post).toHaveBeenCalledWith('/api/uploads/5/cancel');
  });

  it('discardUpload sends DELETE to /api/uploads/{id}', async () => {
    vi.mocked(api.delete).mockResolvedValue({ status: 204, data: '' });

    await expect(discardUpload(5)).resolves.toBeUndefined();

    expect(api.delete).toHaveBeenCalledWith('/api/uploads/5');
  });

  it('saveUpload posts the items in the given order and returns savedCount', async () => {
    vi.mocked(api.post).mockResolvedValue({ status: 201, data: { data: { savedCount: 2 } } });
    const items: UploadSaveItem[] = [
      { type: 'EXPENSE', categoryId: 1, amount: 12000, ledgerDate: '2026-12-02', memo: '점심', paymentMethod: '카드' },
      { type: 'INCOME', categoryId: 2, amount: 30000, ledgerDate: '2026-12-01', memo: null, paymentMethod: null },
    ];

    await expect(saveUpload(5, items)).resolves.toEqual({ savedCount: 2 });

    expect(api.post).toHaveBeenCalledWith('/api/uploads/5/ledgers', { items });
  });

  it('fetchAiUsages returns the items of /api/ai/usages', async () => {
    const items = [
      {
        feature: 'UPLOAD_SCAN',
        period: 'DAY',
        limit: 20,
        used: 3,
        remaining: 17,
        resetAt: '2026-12-27T15:00:00Z',
      },
    ];
    vi.mocked(api.get).mockResolvedValue({ status: 200, data: { data: { items } } });

    await expect(fetchAiUsages()).resolves.toEqual(items);

    expect(vi.mocked(api.get).mock.calls[0][0]).toBe('/api/ai/usages');
  });

  it('fetchAiUsages passes _background', async () => {
    vi.mocked(api.get).mockResolvedValue({ status: 200, data: { data: { items: [] } } });

    await expect(fetchAiUsages({ _background: true })).resolves.toEqual([]);

    expect(api.get).toHaveBeenCalledWith('/api/ai/usages', { _background: true });
  });
});
