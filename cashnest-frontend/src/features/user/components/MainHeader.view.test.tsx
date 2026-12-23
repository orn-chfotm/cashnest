import { cleanup, render, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MainHeaderView } from './MainHeader.view';

vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn(), replace: vi.fn(), refresh: vi.fn() }) }));
vi.mock('../api/auth.api', () => ({ signup: vi.fn(), login: vi.fn(), logout: vi.fn() }));

afterEach(cleanup);

describe('MainHeaderView (H10, Q10)', () => {
  it('has only the calendar and settings menu links', () => {
    render(<MainHeaderView email="admin@cashnest.local" />);

    const links = within(screen.getByRole('navigation')).getAllByRole('link');

    expect(links.map((link) => [link.textContent, link.getAttribute('href')])).toEqual([
      ['캘린더', '/calendar'],
      ['설정', '/settings'],
    ]);
    expect(screen.queryByRole('link', { name: '통계' })).toBeNull();
  });

  it('keeps the brand link to calendar, the member email and the logout button', () => {
    render(<MainHeaderView email="admin@cashnest.local" />);

    expect(screen.getByRole('link', { name: 'CashNest' }).getAttribute('href')).toBe('/calendar');
    expect(screen.getByText('admin@cashnest.local')).toBeTruthy();
    expect(screen.getByRole('button', { name: '로그아웃' })).toBeTruthy();
  });
});
