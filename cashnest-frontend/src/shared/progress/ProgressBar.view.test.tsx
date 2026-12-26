import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { ProgressBarView } from './ProgressBar.view';

describe('ProgressBarView', () => {
  afterEach(cleanup);

  it('숨김일 때도 요소는 렌더되고 보조기기에서는 빠진다', () => {
    render(<ProgressBarView visible={false} />);
    const bar = screen.getByRole('progressbar', { hidden: true });
    expect(bar).toBeTruthy();
    expect(bar.getAttribute('aria-hidden')).toBe('true');
    expect(bar.getAttribute('data-visible')).toBe('false');
    expect(screen.queryByRole('progressbar')).toBeNull();
  });

  it('보일 때는 보조기기에 안내 문구와 함께 노출된다', () => {
    render(<ProgressBarView visible />);
    const bar = screen.getByRole('progressbar');
    expect(bar.getAttribute('aria-hidden')).toBeNull();
    expect(bar.getAttribute('data-visible')).toBe('true');
    expect(bar.getAttribute('aria-label')).toBe('불러오는 중입니다.');
  });

  it('불확정형이라 aria-valuenow가 없고 live region이 아니다', () => {
    render(<ProgressBarView visible />);
    const bar = screen.getByRole('progressbar');
    expect(bar.hasAttribute('aria-valuenow')).toBe(false);
    expect(bar.hasAttribute('aria-live')).toBe(false);
  });

  it('보임 값이 바뀌어도 같은 요소를 유지한다', () => {
    const { rerender } = render(<ProgressBarView visible={false} />);
    const before = screen.getByRole('progressbar', { hidden: true });
    rerender(<ProgressBarView visible />);
    expect(screen.getByRole('progressbar')).toBe(before);
  });
});
