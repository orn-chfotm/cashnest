import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { LedgerCalendarSkeletonView } from './LedgerCalendarSkeleton.view';

afterEach(cleanup);

describe('LedgerCalendarSkeletonView', () => {
  it('announces the loading state once and hides the blocks from assistive technology', () => {
    const { container } = render(<LedgerCalendarSkeletonView />);

    const status = screen.getByRole('status');
    expect(screen.getAllByRole('status')).toHaveLength(1);
    expect(status.getAttribute('aria-busy')).toBe('true');
    expect(screen.getAllByText('불러오는 중입니다.')).toHaveLength(1);
    expect(screen.getByText('불러오는 중입니다.').closest('[aria-hidden="true"]')).toBeNull();
    expect(container.querySelector('[aria-hidden="true"]')).not.toBeNull();
  });
});
