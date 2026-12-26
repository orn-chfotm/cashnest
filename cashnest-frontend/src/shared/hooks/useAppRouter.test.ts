import { renderHook } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { startNavigation } from '@/shared/progress/navigationProgress';
import { useAppRouter } from './useAppRouter';

const router = {
  push: vi.fn(),
  replace: vi.fn(),
  back: vi.fn(),
  forward: vi.fn(),
  refresh: vi.fn(),
  prefetch: vi.fn(),
};

vi.mock('next/navigation', () => ({ useRouter: () => router }));
vi.mock('@/shared/progress/navigationProgress', () => ({
  startNavigation: vi.fn((navigate: () => void) => navigate()),
}));

describe('useAppRouter', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('runs router.refresh through startNavigation', () => {
    const { result } = renderHook(() => useAppRouter());

    result.current.refresh();

    expect(startNavigation).toHaveBeenCalledTimes(1);
    expect(router.refresh).toHaveBeenCalledTimes(1);
  });

  it('passes push, replace and back through without startNavigation', () => {
    const { result } = renderHook(() => useAppRouter());

    result.current.push('/a');
    result.current.replace('/b');
    result.current.back();

    expect(router.push).toHaveBeenCalledWith('/a');
    expect(router.replace).toHaveBeenCalledWith('/b');
    expect(router.back).toHaveBeenCalledTimes(1);
    expect(startNavigation).not.toHaveBeenCalled();
  });
});
