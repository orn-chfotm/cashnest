import { beforeEach, describe, expect, it, vi } from 'vitest';
import { decreaseRequest, getCount, increaseRequest, subscribe } from './requestCount';

describe('requestCount store', () => {
  beforeEach(() => {
    // 앞선 테스트가 남긴 값을 비운다(0 아래로 내려가지 않으므로 충분히 감소시킨다)
    for (let i = 0; i < 10; i += 1) decreaseRequest();
  });

  it('starts from 0 and counts up and down', () => {
    expect(getCount()).toBe(0);
    increaseRequest();
    increaseRequest();
    expect(getCount()).toBe(2);
    decreaseRequest();
    expect(getCount()).toBe(1);
    decreaseRequest();
    expect(getCount()).toBe(0);
  });

  it('never goes below 0', () => {
    decreaseRequest();
    decreaseRequest();
    expect(getCount()).toBe(0);
    increaseRequest();
    expect(getCount()).toBe(1);
  });

  it('notifies subscribers on every change and stops after unsubscribe', () => {
    const listener = vi.fn();
    const unsubscribe = subscribe(listener);

    increaseRequest();
    decreaseRequest();
    expect(listener).toHaveBeenCalledTimes(2);

    unsubscribe();
    increaseRequest();
    expect(listener).toHaveBeenCalledTimes(2);
  });
});
