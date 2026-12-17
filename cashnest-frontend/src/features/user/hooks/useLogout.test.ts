import { act, renderHook } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { logout } from '../api/auth.api';
import { useLogout } from './useLogout';

vi.mock('../api/auth.api', () => ({ signup: vi.fn(), login: vi.fn(), logout: vi.fn() }));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));

describe('useLogout', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('calls logout once when onLogout runs', async () => {
    vi.mocked(logout).mockResolvedValue();
    const { result } = renderHook(() => useLogout());

    await act(async () => {
      result.current.onLogout();
    });

    expect(logout).toHaveBeenCalledTimes(1);
  });

  it('is pending while logout runs and not pending after', async () => {
    let resolve!: () => void;
    vi.mocked(logout).mockReturnValue(
      new Promise<void>((r) => {
        resolve = r;
      }),
    );
    const { result } = renderHook(() => useLogout());

    act(() => {
      result.current.onLogout();
    });
    expect(result.current.isPending).toBe(true);

    await act(async () => {
      resolve();
    });
    expect(result.current.isPending).toBe(false);
  });

  it('calls logout only once for duplicate calls while pending', async () => {
    vi.mocked(logout).mockReturnValue(new Promise<void>(() => {}));
    const { result } = renderHook(() => useLogout());

    act(() => {
      result.current.onLogout();
      result.current.onLogout();
    });

    expect(logout).toHaveBeenCalledTimes(1);
  });

  it('sends a failure to handleRequestError and stops pending', async () => {
    const error = new Error('failed');
    vi.mocked(logout).mockRejectedValue(error);
    const { result } = renderHook(() => useLogout());

    await act(async () => {
      result.current.onLogout();
    });

    expect(handleRequestError).toHaveBeenCalledWith(error);
    expect(result.current.isPending).toBe(false);
  });
});
