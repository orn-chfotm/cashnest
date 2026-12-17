import { AxiosError, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { api, refreshClient } from './client';

function reply(config: InternalAxiosRequestConfig, status: number, data: unknown = {}) {
  const response = { data, status, statusText: '', headers: {}, config };
  if (status >= 400) {
    return Promise.reject(new AxiosError(`status ${status}`, undefined, config, null, response));
  }
  return Promise.resolve(response);
}

describe('api 401 refresh', () => {
  let apiAdapter: ReturnType<typeof vi.fn<AxiosAdapter>>;
  let refreshAdapter: ReturnType<typeof vi.fn<AxiosAdapter>>;

  beforeEach(() => {
    apiAdapter = vi.fn<AxiosAdapter>();
    refreshAdapter = vi.fn<AxiosAdapter>();
    api.defaults.adapter = apiAdapter;
    refreshClient.defaults.adapter = refreshAdapter;
  });

  it('refreshes once and retries the original request once on 401', async () => {
    apiAdapter
      .mockImplementationOnce((config) => reply(config, 401))
      .mockImplementationOnce((config) => reply(config, 200, { data: 'ok' }));
    refreshAdapter.mockImplementation((config) => reply(config, 204));

    const response = await api.get('/api/categories');

    expect(response.status).toBe(200);
    expect(response.data).toEqual({ data: 'ok' });
    expect(refreshAdapter).toHaveBeenCalledTimes(1);
    expect(refreshAdapter.mock.calls[0][0].url).toBe('/api/auth/refresh');
    expect(refreshAdapter.mock.calls[0][0].method).toBe('post');
    expect(apiAdapter).toHaveBeenCalledTimes(2);
  });

  it('shares one refresh among concurrent 401 requests and retries each of them', async () => {
    const firstCalls = new Set<string>();
    apiAdapter.mockImplementation((config) => {
      const url = config.url ?? '';
      if (!firstCalls.has(url)) {
        firstCalls.add(url);
        return reply(config, 401);
      }
      return reply(config, 200, { data: url });
    });
    let finishRefresh = () => {};
    refreshAdapter.mockImplementation(
      (config) =>
        new Promise((resolve) => {
          finishRefresh = () => resolve(reply(config, 204));
        }),
    );

    const pending = Promise.all([api.get('/api/a'), api.get('/api/b'), api.get('/api/c')]);
    await vi.waitFor(() => expect(apiAdapter).toHaveBeenCalledTimes(3));
    await vi.waitFor(() => expect(refreshAdapter).toHaveBeenCalledTimes(1));
    finishRefresh();
    const responses = await pending;

    expect(responses.map((response) => response.data)).toEqual([
      { data: '/api/a' },
      { data: '/api/b' },
      { data: '/api/c' },
    ]);
    expect(refreshAdapter).toHaveBeenCalledTimes(1);
    expect(apiAdapter).toHaveBeenCalledTimes(6);
  });

  it('does not refresh when a request under /api/auth/ gets 401', async () => {
    apiAdapter.mockImplementation((config) => reply(config, 401));

    await expect(api.post('/api/auth/login', {})).rejects.toMatchObject({
      response: { status: 401 },
    });

    expect(refreshAdapter).not.toHaveBeenCalled();
    expect(apiAdapter).toHaveBeenCalledTimes(1);
  });

  it('rejects with the original error without retrying when the refresh fails', async () => {
    apiAdapter.mockImplementation((config) => reply(config, 401, { code: 'EXPIRED' }));
    refreshAdapter.mockImplementation((config) => reply(config, 401));

    await expect(api.get('/api/categories')).rejects.toMatchObject({
      response: { status: 401, data: { code: 'EXPIRED' } },
    });

    expect(refreshAdapter).toHaveBeenCalledTimes(1);
    expect(apiAdapter).toHaveBeenCalledTimes(1);
  });

  it('does not refresh again when the retried request gets 401 again', async () => {
    apiAdapter.mockImplementation((config) => reply(config, 401));
    refreshAdapter.mockImplementation((config) => reply(config, 204));

    await expect(api.get('/api/categories')).rejects.toMatchObject({
      response: { status: 401 },
    });

    expect(refreshAdapter).toHaveBeenCalledTimes(1);
    expect(apiAdapter).toHaveBeenCalledTimes(2);
  });

  it('sends the XSRF-TOKEN cookie as the X-XSRF-TOKEN header on the refresh instance', () => {
    expect(refreshClient.defaults.xsrfCookieName).toBe('XSRF-TOKEN');
    expect(refreshClient.defaults.xsrfHeaderName).toBe('X-XSRF-TOKEN');
    expect(refreshClient.interceptors.response).not.toBe(api.interceptors.response);
  });
});
