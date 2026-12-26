import { cleanup, render } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import type { CategoryIcon } from '../types/category.types';
import { CategoryIconView } from './CategoryIcon.view';

afterEach(cleanup);

describe('CategoryIconView (F2)', () => {
  it('draws the icon of the given code inside a circle with the given HEX as solid background', () => {
    const { container } = render(<CategoryIconView color="#EF4444" icon="HEART_PULSE" />);

    const circle = container.firstElementChild as HTMLElement;
    expect(circle.classList.contains('rounded-full')).toBe(true);
    expect(circle.style.backgroundColor).toBe('rgb(239, 68, 68)');
    expect(circle.querySelector('svg.lucide-heart-pulse')).not.toBeNull();
  });

  it('draws a different icon and color for different values', () => {
    const { container } = render(<CategoryIconView color="#3B82F6" icon="WALLET" />);

    const circle = container.firstElementChild as HTMLElement;
    expect(circle.style.backgroundColor).toBe('rgb(59, 130, 246)');
    expect(circle.querySelector('svg.lucide-wallet')).not.toBeNull();
  });

  it('uses a white icon on a dark color and a slate-900 icon on a light color', () => {
    const dark = render(<CategoryIconView color="#3B82F6" icon="WALLET" />).container.firstElementChild;
    const light = render(<CategoryIconView color="#EAB308" icon="WALLET" />).container.firstElementChild;

    expect(dark?.classList.contains('text-white')).toBe(true);
    expect(light?.classList.contains('text-slate-900')).toBe(true);
    expect(light?.classList.contains('text-white')).toBe(false);
  });

  it('falls back to the ellipsis icon for an unknown code without throwing, keeping the circle and color', () => {
    const { container } = render(
      <CategoryIconView color="#EF4444" icon={'UNKNOWN_CODE' as CategoryIcon} />,
    );

    const circle = container.firstElementChild as HTMLElement;
    expect(circle.classList.contains('rounded-full')).toBe(true);
    expect(circle.style.backgroundColor).toBe('rgb(239, 68, 68)');
    expect(circle.querySelector('svg.lucide-ellipsis')).not.toBeNull();
  });

  it('is decorative: hidden from assistive technology', () => {
    const { container } = render(<CategoryIconView color="#6B7280" icon="ELLIPSIS" />);

    expect(container.firstElementChild?.getAttribute('aria-hidden')).toBe('true');
  });
});
