import { act, renderHook } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { useRequest } from './useRequest';

vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));

describe('useRequest', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('ignores a second run while the first one is pending', async () => {
    let finish = () => {};
    const first = vi.fn(() => new Promise<void>((resolve) => (finish = resolve)));
    const second = vi.fn(async () => {});
    const { result } = renderHook(() => useRequest());

    let pending = Promise.resolve();
    act(() => {
      pending = result.current.run(first);
      result.current.run(second); // same render: isPending is not updated yet
    });

    expect(result.current.isPending).toBe(true);
    expect(first).toHaveBeenCalledTimes(1);
    expect(second).not.toHaveBeenCalled();

    await act(async () => {
      finish();
      await pending;
    });

    expect(result.current.isPending).toBe(false);
    await act(() => result.current.run(second));
    expect(second).toHaveBeenCalledTimes(1);
  });

  it('calls handleRequestError by default when the task fails', async () => {
    const error = new Error('failed');
    const { result } = renderHook(() => useRequest());

    await act(() => result.current.run(() => Promise.reject(error)));

    expect(handleRequestError).toHaveBeenCalledWith(error);
    expect(result.current.isPending).toBe(false);
  });

  it('calls the given error handler instead of handleRequestError', async () => {
    const error = new Error('failed');
    const onError = vi.fn();
    const { result } = renderHook(() => useRequest());

    await act(() => result.current.run(() => Promise.reject(error), onError));

    expect(onError).toHaveBeenCalledWith(error);
    expect(handleRequestError).not.toHaveBeenCalled();
  });
});
