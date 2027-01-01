import { AxiosError, CanceledError, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { getCount, subscribe } from '@/shared/progress/requestCount';
import { api, refreshClient } from './client';

function reply(config: InternalAxiosRequestConfig, status: number, data: unknown = {}) {
  const response = { data, status, statusText: '', headers: {}, config };
  if (status >= 400) {
    return Promise.reject(new AxiosError(`status ${status}`, undefined, config, null, response));
  }
  return Promise.resolve(response);
}

/** 구독자에게 전달된 요청 수 이력을 기록한다. */
function recordCounts() {
  const history: number[] = [];
  const unsubscribe = subscribe(() => history.push(getCount()));
  return { history, unsubscribe };
}

describe('api request count with _background', () => {
  let apiAdapter: ReturnType<typeof vi.fn<AxiosAdapter>>;
  let refreshAdapter: ReturnType<typeof vi.fn<AxiosAdapter>>;
  let history: number[];

  beforeEach(() => {
    apiAdapter = vi.fn<AxiosAdapter>();
    refreshAdapter = vi.fn<AxiosAdapter>();
    api.defaults.adapter = apiAdapter;
    refreshClient.defaults.adapter = refreshAdapter;
    const recorded = recordCounts();
    history = recorded.history;
    return recorded.unsubscribe;
  });

  it('does not change the count for a successful background request', async () => {
    apiAdapter.mockImplementation((config) => reply(config, 200));

    await api.get('/api/uploads', { _background: true });

    expect(history).toEqual([]);
    expect(getCount()).toBe(0);
  });

  it('does not change the count for a failed background request', async () => {
    apiAdapter.mockImplementation((config) => reply(config, 500));

    await expect(api.get('/api/uploads', { _background: true })).rejects.toMatchObject({
      response: { status: 500 },
    });

    expect(history).toEqual([]);
  });

  it('does not change the count when a background request is refreshed and retried after 401', async () => {
    apiAdapter
      .mockImplementationOnce((config) => reply(config, 401))
      .mockImplementationOnce((config) => reply(config, 200));
    refreshAdapter.mockImplementation((config) => reply(config, 204));

    await api.get('/api/uploads', { _background: true });

    // 재발급과 재시도 동작은 그대로다
    expect(refreshAdapter).toHaveBeenCalledTimes(1);
    expect(apiAdapter).toHaveBeenCalledTimes(2);
    expect(history).toEqual([]);
  });

  it('does not change the count when the refresh for a background request fails', async () => {
    apiAdapter.mockImplementation((config) => reply(config, 401));
    refreshAdapter.mockImplementation((config) => reply(config, 401));

    await expect(api.get('/api/uploads', { _background: true })).rejects.toMatchObject({
      response: { status: 401 },
    });

    expect(refreshAdapter).toHaveBeenCalledTimes(1);
    expect(apiAdapter).toHaveBeenCalledTimes(1);
    expect(history).toEqual([]);
  });

  it('keeps the count of a foreground request when a background request is aborted', async () => {
    let finish = () => {};
    apiAdapter.mockImplementation((config) =>
      config._background
        ? new Promise((_resolve, reject) => {
            config.signal?.addEventListener?.('abort', () => reject(new CanceledError(undefined, config)));
          })
        : new Promise((resolve) => {
            finish = () => resolve(reply(config, 200));
          }),
    );
    const controller = new AbortController();
    const foreground = api.get('/api/categories');
    const background = api.get('/api/uploads', { signal: controller.signal, _background: true });
    await vi.waitFor(() => expect(apiAdapter).toHaveBeenCalledTimes(2));

    controller.abort();
    await expect(background).rejects.toBeInstanceOf(CanceledError);

    expect(getCount()).toBe(1);
    finish();
    await foreground;
    expect(history).toEqual([1, 0]);
  });

  it('still counts a request with _background false', async () => {
    apiAdapter.mockImplementation((config) => reply(config, 200));

    await api.get('/api/uploads', { _background: false });

    expect(history).toEqual([1, 0]);
  });
});
