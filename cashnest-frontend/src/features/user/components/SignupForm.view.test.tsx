import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { SignupFormView } from './SignupForm.view';

vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn() }) }));
vi.mock('../api/auth.api', () => ({ signup: vi.fn(), login: vi.fn(), logout: vi.fn() }));

afterEach(cleanup);

function isBelow(input: HTMLElement, message: HTMLElement) {
  return Boolean(input.compareDocumentPosition(message) & Node.DOCUMENT_POSITION_FOLLOWING);
}

describe('SignupFormView (C1)', () => {
  it('shows validation messages below each input on submit', () => {
    render(<SignupFormView />);

    fireEvent.click(screen.getByRole('button', { name: '가입하기' }));

    const emailInput = screen.getByLabelText('이메일');
    const passwordInput = screen.getByLabelText('비밀번호');
    const emailMessage = screen.getByText('이메일을 입력해주세요.');
    const passwordMessage = screen.getByText('비밀번호를 입력해주세요.');
    expect(isBelow(emailInput, emailMessage)).toBe(true);
    expect(isBelow(emailMessage, passwordInput)).toBe(true);
    expect(isBelow(passwordInput, passwordMessage)).toBe(true);
  });

  it('shows the confirm message below the confirm input and after the password message', () => {
    render(<SignupFormView />);

    fireEvent.click(screen.getByRole('button', { name: '가입하기' }));

    const passwordMessage = screen.getByText('비밀번호를 입력해주세요.');
    const confirmInput = screen.getByLabelText('비밀번호 확인');
    const confirmMessage = screen.getByText('비밀번호 확인을 입력해주세요.');
    expect(isBelow(passwordMessage, confirmInput)).toBe(true);
    expect(isBelow(confirmInput, confirmMessage)).toBe(true);
  });

  it('shows a mismatch message and removes it when the confirm value is edited', () => {
    render(<SignupFormView />);

    fireEvent.change(screen.getByLabelText('이메일'), { target: { value: 'user@example.com' } });
    fireEvent.change(screen.getByLabelText('비밀번호'), { target: { value: 'Abcdefgh123!' } });
    fireEvent.change(screen.getByLabelText('비밀번호 확인'), { target: { value: 'Abcdefgh123?' } });
    fireEvent.click(screen.getByRole('button', { name: '가입하기' }));
    expect(screen.getByText('비밀번호가 일치하지 않습니다.')).toBeTruthy();

    fireEvent.change(screen.getByLabelText('비밀번호 확인'), { target: { value: 'Abcdefgh123!' } });
    expect(screen.queryByText('비밀번호가 일치하지 않습니다.')).toBeNull();
  });

  it('gives the two visibility toggles distinct accessible names', () => {
    render(<SignupFormView />);

    expect(screen.getAllByRole('button', { name: '비밀번호 보기' })).toHaveLength(1);
    expect(screen.getAllByRole('button', { name: '비밀번호 확인 보기' })).toHaveLength(1);
  });

  it('toggles the confirm field visibility independently of the password field', () => {
    render(<SignupFormView />);

    fireEvent.click(screen.getByRole('button', { name: '비밀번호 확인 보기' }));

    expect(screen.getByRole('button', { name: '비밀번호 확인 숨기기' })).toBeTruthy();
    expect(screen.getByLabelText('비밀번호 확인').getAttribute('type')).toBe('text');
    expect(screen.getByLabelText('비밀번호').getAttribute('type')).toBe('password');
  });

  it('toggles the password field visibility independently of the confirm field', () => {
    render(<SignupFormView />);

    fireEvent.click(screen.getByRole('button', { name: '비밀번호 보기' }));

    expect(screen.getByRole('button', { name: '비밀번호 숨기기' })).toBeTruthy();
    expect(screen.getByLabelText('비밀번호').getAttribute('type')).toBe('text');
    expect(screen.getByLabelText('비밀번호 확인').getAttribute('type')).toBe('password');
  });

  it('changes the password message when the value is corrected', () => {
    render(<SignupFormView />);
    const passwordInput = screen.getByLabelText('비밀번호');

    fireEvent.change(passwordInput, { target: { value: 'abc' } });
    fireEvent.click(screen.getByRole('button', { name: '가입하기' }));
    expect(screen.getByText('비밀번호는 12자 이상 16자 이하로 입력해주세요.')).toBeTruthy();

    fireEvent.change(passwordInput, { target: { value: 'Abcdefgh1234' } });
    expect(screen.queryByText('비밀번호는 12자 이상 16자 이하로 입력해주세요.')).toBeNull();
    fireEvent.click(screen.getByRole('button', { name: '가입하기' }));
    expect(
      screen.getByText('비밀번호는 영문, 숫자, 특수문자를 각각 1개 이상 포함하고 공백·한글 없이 입력해주세요.'),
    ).toBeTruthy();
  });
});
