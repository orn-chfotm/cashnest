import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { LoginFormView } from './LoginForm.view';

vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock('../api/auth.api', () => ({ signup: vi.fn(), login: vi.fn(), logout: vi.fn() }));

afterEach(cleanup);

function isBelow(input: HTMLElement, message: HTMLElement) {
  return Boolean(input.compareDocumentPosition(message) & Node.DOCUMENT_POSITION_FOLLOWING);
}

describe('LoginFormView (C1)', () => {
  it('shows validation messages below each input on submit', () => {
    render(<LoginFormView />);

    fireEvent.click(screen.getByRole('button', { name: '로그인' }));

    const emailInput = screen.getByLabelText('이메일');
    const passwordInput = screen.getByLabelText('비밀번호');
    const emailMessage = screen.getByText('이메일을 입력해주세요.');
    const passwordMessage = screen.getByText('비밀번호를 입력해주세요.');
    expect(isBelow(emailInput, emailMessage)).toBe(true);
    expect(isBelow(emailMessage, passwordInput)).toBe(true);
    expect(isBelow(passwordInput, passwordMessage)).toBe(true);
  });

  it('removes the message when the value is corrected', () => {
    render(<LoginFormView />);

    fireEvent.click(screen.getByRole('button', { name: '로그인' }));
    expect(screen.getByText('이메일을 입력해주세요.')).toBeTruthy();

    fireEvent.change(screen.getByLabelText('이메일'), { target: { value: 'admin' } });
    expect(screen.queryByText('이메일을 입력해주세요.')).toBeNull();
    expect(screen.getByText('비밀번호를 입력해주세요.')).toBeTruthy();
  });

  it('names the visibility toggle after the password field', () => {
    render(<LoginFormView />);

    expect(screen.getAllByRole('button', { name: '비밀번호 보기' })).toHaveLength(1);
  });

  it('has a link to the signup page', () => {
    render(<LoginFormView />);

    expect(screen.getByRole('link', { name: '회원가입' }).getAttribute('href')).toBe('/signup');
  });
});
