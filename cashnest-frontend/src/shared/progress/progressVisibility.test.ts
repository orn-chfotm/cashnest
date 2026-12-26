import { describe, expect, it } from 'vitest';
import { evaluateProgressVisibility } from './progressVisibility';

// 기대값은 기획의 표시 지연 200ms, 최소 표시 500ms를 숫자로 직접 쓴다.
describe('evaluateProgressVisibility', () => {
  it('stays hidden while idle', () => {
    expect(
      evaluateProgressVisibility({ active: false, visible: false, activeSince: null, visibleSince: null, now: 1000 }),
    ).toEqual({ visible: false, waitMs: null });
  });

  it('stays hidden before 200ms and asks to re-check after the remaining time', () => {
    expect(
      evaluateProgressVisibility({ active: true, visible: false, activeSince: 1000, visibleSince: null, now: 1050 }),
    ).toEqual({ visible: false, waitMs: 150 });
  });

  it('shows at 200ms after activation', () => {
    expect(
      evaluateProgressVisibility({ active: true, visible: false, activeSince: 1000, visibleSince: null, now: 1200 }),
    ).toEqual({ visible: true, waitMs: null });
  });

  it('shows after more than 200ms', () => {
    expect(
      evaluateProgressVisibility({ active: true, visible: false, activeSince: 1000, visibleSince: null, now: 1350 }),
    ).toEqual({ visible: true, waitMs: null });
  });

  it('does not show when it ended within 200ms', () => {
    expect(
      evaluateProgressVisibility({ active: false, visible: false, activeSince: null, visibleSince: null, now: 1100 }),
    ).toEqual({ visible: false, waitMs: null });
  });

  it('keeps showing while active', () => {
    expect(
      evaluateProgressVisibility({ active: true, visible: true, activeSince: 1000, visibleSince: 1200, now: 5000 }),
    ).toEqual({ visible: true, waitMs: null });
  });

  it('keeps showing until 500ms after it appeared even if it ended', () => {
    expect(
      evaluateProgressVisibility({ active: false, visible: true, activeSince: null, visibleSince: 1200, now: 1300 }),
    ).toEqual({ visible: true, waitMs: 400 });
  });

  it('hides at 500ms after it appeared once ended', () => {
    expect(
      evaluateProgressVisibility({ active: false, visible: true, activeSince: null, visibleSince: 1200, now: 1700 }),
    ).toEqual({ visible: false, waitMs: null });
  });

  it('hides when ended long after it appeared', () => {
    expect(
      evaluateProgressVisibility({ active: false, visible: true, activeSince: null, visibleSince: 1200, now: 9000 }),
    ).toEqual({ visible: false, waitMs: null });
  });

  it('keeps showing without waiting when re-activated while waiting to hide', () => {
    expect(
      evaluateProgressVisibility({ active: true, visible: true, activeSince: 1400, visibleSince: 1200, now: 1500 }),
    ).toEqual({ visible: true, waitMs: null });
  });
});
