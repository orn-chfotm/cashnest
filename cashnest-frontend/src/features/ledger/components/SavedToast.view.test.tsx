import { act, cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { SavedToast } from '../lib/savedToast';
import { SavedToastView } from './SavedToast.view';

const TOAST: SavedToast = {
  message: '12월 20일에 저장했습니다',
  actionLabel: '보기',
  href: '/calendar?month=2026-12&date=2026-12-20',
};

beforeEach(() => {
  vi.useFakeTimers();
});

afterEach(() => {
  cleanup();
  vi.useRealTimers();
});

describe('SavedToastView (F12)', () => {
  it('keeps an empty polite status region while there is no toast, so a later toast is announced', () => {
    render(<SavedToastView toast={null} onClose={vi.fn()} />);

    const region = screen.getByRole('status');

    expect(region.getAttribute('aria-live')).toBe('polite');
    expect(region.textContent).toBe('');
  });

  it('shows the message inside the status region with a link to the saved day and a close button', () => {
    render(<SavedToastView toast={TOAST} onClose={vi.fn()} />);

    const region = screen.getByRole('status');

    expect(region.textContent).toContain('12월 20일에 저장했습니다');
    expect(screen.getByRole('link', { name: '보기' }).getAttribute('href')).toBe('/calendar?month=2026-12&date=2026-12-20');
    expect(screen.getByRole('button', { name: '닫기' })).toBeTruthy();
  });

  it('closes with the close button', () => {
    const onClose = vi.fn();
    render(<SavedToastView toast={TOAST} onClose={onClose} />);

    fireEvent.click(screen.getByRole('button', { name: '닫기' }));

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('closes when the link is followed', () => {
    const onClose = vi.fn();
    render(<SavedToastView toast={TOAST} onClose={onClose} />);

    fireEvent.click(screen.getByRole('link', { name: '보기' }));

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('closes by itself after 5 seconds', () => {
    const onClose = vi.fn();
    render(<SavedToastView toast={TOAST} onClose={onClose} />);

    act(() => {
      vi.advanceTimersByTime(4999);
    });
    expect(onClose).not.toHaveBeenCalled();

    act(() => {
      vi.advanceTimersByTime(1);
    });
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('restarts the 5 seconds for a newer toast', () => {
    const onClose = vi.fn();
    const { rerender } = render(<SavedToastView toast={TOAST} onClose={onClose} />);
    act(() => {
      vi.advanceTimersByTime(3000);
    });

    rerender(<SavedToastView toast={{ ...TOAST, message: '12월 21일에 저장했습니다' }} onClose={onClose} />);
    act(() => {
      vi.advanceTimersByTime(3000);
    });
    expect(onClose).not.toHaveBeenCalled();

    act(() => {
      vi.advanceTimersByTime(2000);
    });
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('does not start a timer without a toast', () => {
    const onClose = vi.fn();
    render(<SavedToastView toast={null} onClose={onClose} />);

    act(() => {
      vi.advanceTimersByTime(10000);
    });

    expect(onClose).not.toHaveBeenCalled();
  });
});
