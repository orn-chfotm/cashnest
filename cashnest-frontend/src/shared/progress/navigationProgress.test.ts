import { afterEach, describe, expect, it, vi } from 'vitest';
import { markNavigationStart, registerNavigationPending, startNavigation } from './navigationProgress';

describe('navigationProgress', () => {
  afterEach(() => {
    registerNavigationPending(null);
  });

  it('ignores markNavigationStart without throwing when nothing is registered', () => {
    expect(() => markNavigationStart()).not.toThrow();
  });

  it('calls the registered setter with true', () => {
    const setter = vi.fn();
    registerNavigationPending(setter);

    markNavigationStart();

    expect(setter).toHaveBeenCalledTimes(1);
    expect(setter).toHaveBeenCalledWith(true);
  });

  it('does not call a setter that was unregistered', () => {
    const setter = vi.fn();
    registerNavigationPending(setter);
    registerNavigationPending(null);

    markNavigationStart();

    expect(setter).not.toHaveBeenCalled();
  });

  it('marks the start and then runs navigate in startNavigation', () => {
    const order: string[] = [];
    registerNavigationPending(() => order.push('mark'));

    startNavigation(() => order.push('navigate'));

    expect(order).toEqual(['mark', 'navigate']);
  });

  it('runs navigate even when nothing is registered', () => {
    const navigate = vi.fn();

    startNavigation(navigate);

    expect(navigate).toHaveBeenCalledTimes(1);
  });
});
