import { cleanup, render, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MainTabBarView } from './MainTabBar.view';

let mockPathname = '/calendar';
vi.mock('next/navigation', () => ({ usePathname: () => mockPathname }));

afterEach(cleanup);

describe('MainTabBarView (N1)', () => {
  it('shows the three menu links in order', () => {
    render(<MainTabBarView />);

    const links = within(screen.getByRole('navigation', { name: '하단 메뉴' })).getAllByRole('link');

    expect(links.map((link) => [link.textContent, link.getAttribute('href')])).toEqual([
      ['캘린더', '/calendar'],
      ['통계', '/statistics'],
      ['설정', '/settings'],
    ]);
  });

  it('marks only the current menu with aria-current', () => {
    mockPathname = '/statistics';
    render(<MainTabBarView />);

    expect(screen.getByRole('link', { name: '통계' }).getAttribute('aria-current')).toBe('page');
    expect(screen.getByRole('link', { name: '캘린더' }).getAttribute('aria-current')).toBeNull();
    expect(screen.getByRole('link', { name: '설정' }).getAttribute('aria-current')).toBeNull();
  });

  it('treats ledgers as the calendar menu', () => {
    mockPathname = '/ledgers';
    render(<MainTabBarView />);

    expect(screen.getByRole('link', { name: '캘린더' }).getAttribute('aria-current')).toBe('page');
  });
});
