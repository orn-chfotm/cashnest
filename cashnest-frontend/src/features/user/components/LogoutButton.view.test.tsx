import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { logout } from '../api/auth.api';
import { LogoutButtonView } from './LogoutButton.view';

vi.mock('../api/auth.api', () => ({ signup: vi.fn(), login: vi.fn(), logout: vi.fn() }));

afterEach(cleanup);

describe('LogoutButtonView (C1)', () => {
  it('calls logout when the button is clicked', () => {
    vi.mocked(logout).mockResolvedValue();
    render(<LogoutButtonView />);

    fireEvent.click(screen.getByRole('button', { name: '로그아웃' }));

    expect(logout).toHaveBeenCalledTimes(1);
  });
});
