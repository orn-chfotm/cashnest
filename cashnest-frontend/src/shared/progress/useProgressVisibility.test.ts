import { act, renderHook } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useProgressVisibility } from './useProgressVisibility';

describe('useProgressVisibility', () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  function setup(initial: boolean) {
    return renderHook(({ active }) => useProgressVisibility(active), { initialProps: { active: initial } });
  }

  it('is false when inactive', () => {
    const { result } = setup(false);
    expect(result.current).toBe(false);
  });

  it('does not show when it ends within 200ms', () => {
    const { result, rerender } = setup(true);
    act(() => vi.advanceTimersByTime(199));
    expect(result.current).toBe(false);
    rerender({ active: false });
    act(() => vi.advanceTimersByTime(1000));
    expect(result.current).toBe(false);
  });

  it('shows after 200ms', () => {
    const { result } = setup(true);
    act(() => vi.advanceTimersByTime(199));
    expect(result.current).toBe(false);
    act(() => vi.advanceTimersByTime(1));
    expect(result.current).toBe(true);
  });

  it('keeps showing for at least 500ms after it appeared, then hides', () => {
    const { result, rerender } = setup(true);
    act(() => vi.advanceTimersByTime(200));
    expect(result.current).toBe(true);

    act(() => vi.advanceTimersByTime(100));
    rerender({ active: false });
    expect(result.current).toBe(true);
    act(() => vi.advanceTimersByTime(399));
    expect(result.current).toBe(true);
    act(() => vi.advanceTimersByTime(1));
    expect(result.current).toBe(false);
  });

  it('hides right away when it ends after 500ms of showing', () => {
    const { result, rerender } = setup(true);
    act(() => vi.advanceTimersByTime(200 + 700));
    expect(result.current).toBe(true);
    rerender({ active: false });
    act(() => vi.advanceTimersByTime(0));
    expect(result.current).toBe(false);
  });

  it('keeps showing when it turns on again while waiting to hide', () => {
    const { result, rerender } = setup(true);
    act(() => vi.advanceTimersByTime(200));
    rerender({ active: false });
    act(() => vi.advanceTimersByTime(100));
    rerender({ active: true });
    act(() => vi.advanceTimersByTime(1000));
    expect(result.current).toBe(true);
  });

  it('handles on-off-on in a row: the second short activation does not show', () => {
    const { result, rerender } = setup(true);
    act(() => vi.advanceTimersByTime(100));
    rerender({ active: false });
    rerender({ active: true });
    act(() => vi.advanceTimersByTime(199));
    expect(result.current).toBe(false);
    act(() => vi.advanceTimersByTime(1));
    expect(result.current).toBe(true);
  });
});
