import { cleanup, render } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { CategoryIconView } from './CategoryIcon.view';

afterEach(cleanup);

describe('CategoryIconView (F2)', () => {
  it('draws the icon of the given code inside a circle with the color of the given code', () => {
    const { container } = render(<CategoryIconView color="RED" icon="HEART_PULSE" />);

    const circle = container.firstElementChild;
    expect(circle?.classList.contains('rounded-full')).toBe(true);
    expect(circle?.classList.contains('bg-red-100')).toBe(true);
    expect(circle?.classList.contains('text-red-600')).toBe(true);
    expect(circle?.querySelector('svg.lucide-heart-pulse')).not.toBeNull();
  });

  it('draws a different icon and color for different codes', () => {
    const { container } = render(<CategoryIconView color="BLUE" icon="WALLET" />);

    const circle = container.firstElementChild;
    expect(circle?.classList.contains('bg-blue-100')).toBe(true);
    expect(circle?.classList.contains('text-blue-600')).toBe(true);
    expect(circle?.classList.contains('bg-red-100')).toBe(false);
    expect(circle?.querySelector('svg.lucide-wallet')).not.toBeNull();
  });

  it('is decorative: hidden from assistive technology', () => {
    const { container } = render(<CategoryIconView color="GRAY" icon="ELLIPSIS" />);

    expect(container.firstElementChild?.getAttribute('aria-hidden')).toBe('true');
  });
});
