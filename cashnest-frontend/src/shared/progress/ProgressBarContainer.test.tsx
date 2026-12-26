import { act, cleanup, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ProgressBarContainer } from './ProgressBarContainer';
import { decreaseRequest, increaseRequest } from './requestCount';

describe('ProgressBarContainer', () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });

  afterEach(() => {
    cleanup();
    vi.useRealTimers();
  });

  const isVisible = () =>
    screen.getByRole('progressbar', { hidden: true }).getAttribute('data-visible') === 'true';

  it('처음에는 숨김이지만 요소는 렌더된다', () => {
    render(<ProgressBarContainer />);
    expect(isVisible()).toBe(false);
  });

  it('요청이 200ms 안에 끝나면 보이지 않는다', () => {
    render(<ProgressBarContainer />);
    act(() => increaseRequest());
    act(() => vi.advanceTimersByTime(150));
    act(() => decreaseRequest());
    act(() => vi.advanceTimersByTime(1000));
    expect(isVisible()).toBe(false);
  });

  it('요청 200ms 경과 시 보이고 종료 후 최소 표시 시간 뒤 숨는다', () => {
    render(<ProgressBarContainer />);
    act(() => increaseRequest());
    act(() => vi.advanceTimersByTime(200));
    expect(isVisible()).toBe(true);
    expect(screen.getByRole('progressbar')).toBeTruthy();

    act(() => decreaseRequest());
    act(() => vi.advanceTimersByTime(499));
    expect(isVisible()).toBe(true);
    act(() => vi.advanceTimersByTime(1));
    expect(isVisible()).toBe(false);
  });

  it('동시 요청은 마지막 요청이 끝날 때까지 유지된다', () => {
    render(<ProgressBarContainer />);
    act(() => {
      increaseRequest();
      increaseRequest();
    });
    act(() => vi.advanceTimersByTime(200));
    act(() => decreaseRequest());
    act(() => vi.advanceTimersByTime(2000));
    expect(isVisible()).toBe(true);
    act(() => decreaseRequest());
    act(() => vi.advanceTimersByTime(500));
    expect(isVisible()).toBe(false);
  });
});
