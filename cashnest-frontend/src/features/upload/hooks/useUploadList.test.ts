import { act, cleanup, renderHook } from '@testing-library/react';
import { AxiosError, AxiosHeaders } from 'axios';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { cancelUpload, discardUpload, fetchAiUsages, fetchUploads } from '../api/upload.api';
import type { AiUsage, Upload, UploadRequestOptions } from '../types/upload.types';
import { useUploadList } from './useUploadList';

vi.mock('../api/upload.api', () => ({
  cancelUpload: vi.fn(),
  discardUpload: vi.fn(),
  fetchAiUsages: vi.fn(),
  fetchUploads: vi.fn(),
}));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));

const upload = (id: number, status: Upload['status']): Upload => ({
  id,
  fileName: `${id}.csv`,
  sourceType: 'SPREADSHEET',
  status,
  failureCode: null,
  candidateCount: null,
  errorCount: null,
  duplicateCount: null,
  duplicateCheck: null,
  createdAt: '2026-12-29T05:02:00Z',
  finishedAt: null,
  expiresAt: null,
});

const usage = (remaining: number): AiUsage => ({
  feature: 'UPLOAD_SCAN',
  period: 'DAY',
  limit: 20,
  used: 20 - remaining,
  remaining,
  resetAt: '2026-12-29T15:00:00Z',
});

const httpError = (status: number, code: string) =>
  new AxiosError('fail', undefined, undefined, undefined, {
    status,
    statusText: '',
    headers: {},
    config: { headers: new AxiosHeaders() },
    data: { code, message: code, details: [] },
  });

let visibility: DocumentVisibilityState = 'visible';

function setVisibility(value: DocumentVisibilityState) {
  visibility = value;
  act(() => {
    document.dispatchEvent(new Event('visibilitychange'));
  });
}

const advance = (ms: number) => act(() => vi.advanceTimersByTimeAsync(ms));

const setup = (uploads: Upload[]) => renderHook(() => useUploadList(uploads, [usage(17)]));

beforeEach(() => {
  vi.resetAllMocks();
  vi.useFakeTimers();
  visibility = 'visible';
  vi.spyOn(document, 'visibilityState', 'get').mockImplementation(() => visibility);
  vi.mocked(fetchAiUsages).mockResolvedValue([usage(18)]);
});

afterEach(() => {
  cleanup();
  vi.useRealTimers();
  vi.restoreAllMocks();
});

describe('useUploadList 상태 조회', () => {
  it('진행 중인 업로드가 없으면 부르지 않는다', async () => {
    setup([upload(1, 'READY'), upload(2, 'FAILED')]);

    await advance(20000);

    expect(fetchUploads).not.toHaveBeenCalled();
  });

  it('응답을 받은 뒤 5초를 세어 _background로 다시 묻는다', async () => {
    let resolve: (value: Upload[]) => void = () => {};
    vi.mocked(fetchUploads).mockImplementation(() => new Promise((done) => (resolve = done)));
    setup([upload(1, 'QUEUED')]);

    await advance(4999);
    expect(fetchUploads).not.toHaveBeenCalled();
    await advance(1);
    expect(fetchUploads).toHaveBeenCalledTimes(1);
    expect(vi.mocked(fetchUploads).mock.calls[0][0]?._background).toBe(true);
    expect(vi.mocked(fetchUploads).mock.calls[0][0]?.signal).toBeInstanceOf(AbortSignal);

    await advance(30000);
    expect(fetchUploads).toHaveBeenCalledTimes(1);

    await act(async () => resolve([upload(1, 'PROCESSING')]));
    await advance(4999);
    expect(fetchUploads).toHaveBeenCalledTimes(1);
    await advance(1);
    expect(fetchUploads).toHaveBeenCalledTimes(2);
  });

  it('화면이 가려지면 멈추고 다시 보이면 바로 한 번 묻는다', async () => {
    vi.mocked(fetchUploads).mockResolvedValue([upload(1, 'PROCESSING')]);
    setup([upload(1, 'PROCESSING')]);

    setVisibility('hidden');
    await advance(20000);
    expect(fetchUploads).not.toHaveBeenCalled();

    setVisibility('visible');
    await advance(0);
    expect(fetchUploads).toHaveBeenCalledTimes(1);
    await advance(5000);
    expect(fetchUploads).toHaveBeenCalledTimes(2);
  });

  it('화면을 떠나면 타이머와 요청을 정리한다', async () => {
    let options: UploadRequestOptions | undefined;
    vi.mocked(fetchUploads).mockImplementation((value) => {
      options = value;
      return new Promise(() => {});
    });
    const { unmount } = setup([upload(1, 'QUEUED')]);
    await advance(5000);

    unmount();
    await advance(20000);

    expect(options?.signal?.aborted).toBe(true);
    expect(fetchUploads).toHaveBeenCalledTimes(1);
  });

  it('조회가 실패하면 알리지 않고 다음 차례에 다시 묻는다', async () => {
    vi.mocked(fetchUploads).mockRejectedValue(httpError(500, 'INTERNAL_ERROR'));
    setup([upload(1, 'QUEUED')]);

    await advance(10000);

    expect(fetchUploads).toHaveBeenCalledTimes(2);
    expect(handleRequestError).not.toHaveBeenCalled();
  });

  it('401만 공통 처리에 넘긴다', async () => {
    const error = httpError(401, 'UNAUTHORIZED');
    vi.mocked(fetchUploads).mockRejectedValue(error);
    setup([upload(1, 'QUEUED')]);

    await advance(5000);

    expect(handleRequestError).toHaveBeenCalledWith(error);
  });

  it('READY나 FAILED로 바뀐 것을 보면 남은 횟수를 다시 조회하고 멈춘다', async () => {
    vi.mocked(fetchUploads).mockResolvedValue([upload(1, 'FAILED')]);
    const { result } = setup([upload(1, 'PROCESSING')]);

    await advance(5000);

    expect(result.current.uploads[0].status).toBe('FAILED');
    expect(fetchAiUsages).toHaveBeenCalledTimes(1);
    expect(fetchAiUsages).toHaveBeenCalledWith({ _background: true });
    expect(result.current.usage?.remaining).toBe(18);
    await advance(20000);
    expect(fetchUploads).toHaveBeenCalledTimes(1);
  });

  it('버리기 전에 보낸 조회의 늦은 응답은 버린 항목을 되살리지 않는다', async () => {
    let resolve: (value: Upload[]) => void = () => {};
    vi.mocked(fetchUploads).mockImplementation(() => new Promise((done) => (resolve = done)));
    const { result } = setup([upload(2, 'PROCESSING'), upload(1, 'READY')]);
    await advance(5000);

    await act(async () => result.current.onDiscard(1));
    await act(async () => resolve([upload(2, 'PROCESSING'), upload(1, 'READY')]));

    expect(result.current.uploads.map((item) => item.id)).toEqual([2]);
    await advance(5000);
    expect(fetchUploads).toHaveBeenCalledTimes(2);
  });
});

describe('useUploadList 취소와 버리기', () => {
  it('취소하면 목록에서 빼고 남은 횟수를 다시 조회한다', async () => {
    const { result } = setup([upload(1, 'QUEUED')]);

    await act(async () => result.current.onCancel(1));

    expect(cancelUpload).toHaveBeenCalledWith(1);
    expect(result.current.uploads).toEqual([]);
    expect(fetchAiUsages).toHaveBeenCalledTimes(1);
  });

  it('취소가 409 UPLOAD_ALREADY_FINISHED면 알리지 않고 목록을 다시 불러온다', async () => {
    vi.mocked(cancelUpload).mockRejectedValue(httpError(409, 'UPLOAD_ALREADY_FINISHED'));
    vi.mocked(fetchUploads).mockResolvedValue([upload(1, 'READY')]);
    const { result } = setup([upload(1, 'PROCESSING')]);

    await act(async () => result.current.onCancel(1));

    expect(result.current.uploads[0].status).toBe('READY');
    expect(handleRequestError).not.toHaveBeenCalled();
    expect(fetchAiUsages).toHaveBeenCalledTimes(1);
  });

  it('버리기는 목록에서 빼고 남은 횟수는 조회하지 않는다', async () => {
    const { result } = setup([upload(1, 'FAILED')]);

    await act(async () => result.current.onDiscard(1));

    expect(discardUpload).toHaveBeenCalledWith(1);
    expect(result.current.uploads).toEqual([]);
    expect(fetchAiUsages).not.toHaveBeenCalled();
  });

  it('이미 지워진 업로드를 버리면 알리고 목록을 다시 불러온다', async () => {
    const error = httpError(404, 'UPLOAD_NOT_FOUND');
    vi.mocked(discardUpload).mockRejectedValue(error);
    vi.mocked(fetchUploads).mockResolvedValue([]);
    const { result } = setup([upload(1, 'READY')]);

    await act(async () => result.current.onDiscard(1));

    expect(result.current.uploads).toEqual([]);
    expect(handleRequestError).toHaveBeenCalledWith(error);
  });
});
