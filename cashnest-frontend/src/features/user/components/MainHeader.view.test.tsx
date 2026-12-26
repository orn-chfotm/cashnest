import { cleanup, render, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MainHeaderView } from './MainHeader.view';

let mockPathname = '/calendar';
vi.mock('next/navigation', () => ({
  useRouter: () => ({ push: vi.fn(), replace: vi.fn(), refresh: vi.fn() }),
  usePathname: () => mockPathname,
}));
vi.mock('../api/auth.api', () => ({ signup: vi.fn(), login: vi.fn(), logout: vi.fn() }));

afterEach(cleanup);

describe('MainHeaderView (N1)', () => {
  it('has the calendar, statistics and settings menu links in order', () => {
    render(<MainHeaderView email="admin@cashnest.local" />);

    const links = within(screen.getByRole('navigation', { name: '주 메뉴' })).getAllByRole('link');

    expect(links.map((link) => [link.textContent, link.getAttribute('href')])).toEqual([
      ['캘린더', '/calendar'],
      ['통계', '/statistics'],
      ['설정', '/settings'],
    ]);
  });

  it('marks the current menu with aria-current', () => {
    mockPathname = '/settings/categories/expense';
    render(<MainHeaderView email="admin@cashnest.local" />);

    const nav = within(screen.getByRole('navigation', { name: '주 메뉴' }));
    expect(nav.getByRole('link', { name: '설정' }).getAttribute('aria-current')).toBe('page');
    expect(nav.getByRole('link', { name: '캘린더' }).getAttribute('aria-current')).toBeNull();
  });

  it('keeps the brand link to calendar, the member email and the logout button', () => {
    render(<MainHeaderView email="admin@cashnest.local" />);

    expect(screen.getByRole('link', { name: 'CashNest' }).getAttribute('href')).toBe('/calendar');
    expect(screen.getByText('admin@cashnest.local')).toBeTruthy();
    expect(screen.getByRole('button', { name: '로그아웃' })).toBeTruthy();
  });
});
