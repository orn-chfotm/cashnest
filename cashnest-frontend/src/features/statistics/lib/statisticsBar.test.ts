import { describe, expect, it } from 'vitest';
import { toChangeBars } from './statisticsChart';

describe('toChangeBars', () => {
  it('가장 큰 |diff|를 100으로 두고 폭(%)과 방향을 정한다', () => {
    expect(toChangeBars([200, -100, 0])).toEqual([
      { width: 100, direction: 'increase' },
      { width: 50, direction: 'decrease' },
      { width: 0, direction: 'same' },
    ]);
  });

  it('모두 0이면 폭이 0이다', () => {
    expect(toChangeBars([0, 0])).toEqual([
      { width: 0, direction: 'same' },
      { width: 0, direction: 'same' },
    ]);
  });

  it('빈 배열이면 빈 배열이다', () => {
    expect(toChangeBars([])).toEqual([]);
  });
});
