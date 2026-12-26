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

describe('api request count', () => {
  let apiAdapter: ReturnType<typeof vi.fn<AxiosAdapter>>;
  let refreshAdapter: ReturnType<typeof vi.fn<AxiosAdapter>>;
  let stop: () => void;

  beforeEach(() => {
    apiAdapter = vi.fn<AxiosAdapter>();
    refreshAdapter = vi.fn<AxiosAdapter>();
    api.defaults.adapter = apiAdapter;
    refreshClient.defaults.adapter = refreshAdapter;
    stop = () => {};
    return () => stop();
  });

  it('counts a success as 1 while pending and 0 after it ends', async () => {
    const { history, unsubscribe } = recordCounts();
    stop = unsubscribe;
    let finish = () => {};
    apiAdapter.mockImplementation(
      (config) =>
        new Promise((resolve) => {
          finish = () => resolve(reply(config, 200));
        }),
    );

    const pending = api.get('/api/a');
    await vi.waitFor(() => expect(apiAdapter).toHaveBeenCalled());
    expect(getCount()).toBe(1);
    finish();
    await pending;

    expect(getCount()).toBe(0);
    expect(history).toEqual([1, 0]);
  });

  it('returns to 0 only after all concurrent requests end', async () => {
    const { history, unsubscribe } = recordCounts();
    stop = unsubscribe;
    const finishers: Array<() => void> = [];
    apiAdapter.mockImplementation(
      (config) =>
        new Promise((resolve) => {
          finishers.push(() => resolve(reply(config, 200)));
        }),
    );

    const pending = Promise.all([api.get('/api/a'), api.get('/api/b')]);
    await vi.waitFor(() => expect(finishers).toHaveLength(2));
    expect(getCount()).toBe(2);
    finishers[0]();
    await vi.waitFor(() => expect(getCount()).toBe(1));
    finishers[1]();
    await pending;

    expect(getCount()).toBe(0);
    expect(history).toEqual([1, 2, 1, 0]);
  });

  it('decreases when a request fails', async () => {
    apiAdapter.mockImplementation((config) => reply(config, 500));

    await expect(api.get('/api/a')).rejects.toMatchObject({ response: { status: 500 } });

    expect(getCount()).toBe(0);
  });

  it('decreases when a request is aborted', async () => {
    apiAdapter.mockImplementation(
      (config) =>
        new Promise((_resolve, reject) => {
          config.signal?.addEventListener?.('abort', () => reject(new CanceledError()));
        }),
    );
    const controller = new AbortController();

    const pending = api.get('/api/a', { signal: controller.signal });
    await vi.waitFor(() => expect(getCount()).toBe(1));
    controller.abort();

    await expect(pending).rejects.toBeInstanceOf(CanceledError);
    expect(getCount()).toBe(0);
  });

  it('does not pass through 0 while a 401 request is refreshed and retried', async () => {
    const { history, unsubscribe } = recordCounts();
    stop = unsubscribe;
    apiAdapter
      .mockImplementationOnce((config) => reply(config, 401))
      .mockImplementationOnce((config) => reply(config, 200));
    refreshAdapter.mockImplementation((config) => reply(config, 204));

    await api.get('/api/categories');

    expect(history.length).toBeGreaterThan(0);
    expect(history.slice(0, -1)).not.toContain(0);
    expect(history[history.length - 1]).toBe(0);
    expect(getCount()).toBe(0);
  });

  it('ends at 0 without passing through 0 earlier when the refresh fails', async () => {
    const { history, unsubscribe } = recordCounts();
    stop = unsubscribe;
    apiAdapter.mockImplementation((config) => reply(config, 401));
    refreshAdapter.mockImplementation((config) => reply(config, 401));

    await expect(api.get('/api/categories')).rejects.toMatchObject({ response: { status: 401 } });

    expect(history.length).toBeGreaterThan(0);
    expect(history.slice(0, -1)).not.toContain(0);
    expect(getCount()).toBe(0);
  });

  it('returns to 0 when a request under /api/auth/ gets 401 without refresh', async () => {
    apiAdapter.mockImplementation((config) => reply(config, 401));

    await expect(api.post('/api/auth/login', {})).rejects.toMatchObject({
      response: { status: 401 },
    });

    expect(refreshAdapter).not.toHaveBeenCalled();
    expect(getCount()).toBe(0);
  });
});
