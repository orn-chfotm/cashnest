import { act, renderHook } from '@testing-library/react';
import { AxiosError, type AxiosResponse } from 'axios';
import type { ChangeEvent, FormEvent } from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { login, signup } from '../api/auth.api';
import { useSignupForm } from './useSignupForm';

const push = vi.fn();

vi.mock('next/navigation', () => ({ useRouter: () => ({ push }) }));
vi.mock('../api/auth.api', () => ({ signup: vi.fn(), login: vi.fn(), logout: vi.fn() }));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));

const VALID = { email: 'user@example.com', password: 'Abcdefgh123!' };

function failure(status: number, data: object) {
  return new AxiosError('failed', 'ERR_BAD_REQUEST', undefined, undefined, {
    status,
    data,
  } as AxiosResponse);
}

function change(result: { current: ReturnType<typeof useSignupForm> }, name: string, value: string) {
  act(() => {
    result.current.onChange({ target: { name, value } } as ChangeEvent<HTMLInputElement>);
  });
}

function fill(
  result: { current: ReturnType<typeof useSignupForm> },
  values: typeof VALID,
  passwordConfirm: string = values.password,
) {
  change(result, 'email', values.email);
  change(result, 'password', values.password);
  change(result, 'passwordConfirm', passwordConfirm);
}

async function submit(result: { current: ReturnType<typeof useSignupForm> }) {
  await act(async () => {
    result.current.onSubmit({ preventDefault: vi.fn() } as unknown as FormEvent<HTMLFormElement>);
  });
}

describe('useSignupForm (H1)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('does not request when validation fails and shows field errors', async () => {
    const { result } = renderHook(() => useSignupForm());
    fill(result, { email: '', password: '' });

    await submit(result);

    expect(signup).not.toHaveBeenCalled();
    expect(result.current.errors.email).toBe('이메일을 입력해주세요.');
    expect(result.current.errors.password).toBe('비밀번호를 입력해주세요.');
  });

  it('calls signup then login with the same values and moves to /', async () => {
    vi.mocked(signup).mockResolvedValue({ id: 1, email: VALID.email });
    vi.mocked(login).mockResolvedValue();
    const { result } = renderHook(() => useSignupForm());
    fill(result, VALID);

    await submit(result);

    expect(signup).toHaveBeenCalledWith(VALID);
    expect(login).toHaveBeenCalledWith(VALID);
    expect(vi.mocked(signup).mock.invocationCallOrder[0]).toBeLessThan(
      vi.mocked(login).mock.invocationCallOrder[0],
    );
    expect(push).toHaveBeenCalledWith('/calendar');
  });

  it('does not request when the confirm field is empty', async () => {
    const { result } = renderHook(() => useSignupForm());
    fill(result, VALID, '');

    await submit(result);

    expect(signup).not.toHaveBeenCalled();
    expect(result.current.errors.passwordConfirm).toBe('비밀번호 확인을 입력해주세요.');
  });

  it('does not request when the confirm field differs', async () => {
    const { result } = renderHook(() => useSignupForm());
    fill(result, VALID, 'Abcdefgh123?');

    await submit(result);

    expect(signup).not.toHaveBeenCalled();
    expect(login).not.toHaveBeenCalled();
    expect(result.current.errors.passwordConfirm).toBe('비밀번호가 일치하지 않습니다.');
  });

  it('sends only email and password to signup and login', async () => {
    vi.mocked(signup).mockResolvedValue({ id: 1, email: 'user@example.com' });
    vi.mocked(login).mockResolvedValue();
    const { result } = renderHook(() => useSignupForm());
    fill(result, VALID);

    await submit(result);

    expect(signup).toHaveBeenCalledWith({ email: 'user@example.com', password: 'Abcdefgh123!' });
    expect(login).toHaveBeenCalledWith({ email: 'user@example.com', password: 'Abcdefgh123!' });
  });

  it('keeps the confirm error when the password changes', async () => {
    const { result } = renderHook(() => useSignupForm());
    fill(result, VALID, 'Abcdefgh123?');
    await submit(result);

    change(result, 'password', 'Abcdefgh1234!');

    expect(result.current.errors.passwordConfirm).toBe('비밀번호가 일치하지 않습니다.');
  });

  it('clears only the confirm error when the confirm field changes', async () => {
    const { result } = renderHook(() => useSignupForm());
    fill(result, { email: '', password: 'Abcdefgh123!' }, 'Abcdefgh123?');
    await submit(result);
    expect(result.current.errors.email).toBe('이메일을 입력해주세요.');

    change(result, 'passwordConfirm', 'Abcdefgh123!');

    expect(result.current.errors.passwordConfirm).toBeUndefined();
    expect(result.current.errors.email).toBe('이메일을 입력해주세요.');
  });

  it('shows 400 details under the matching field', async () => {
    vi.mocked(signup).mockRejectedValue(
      failure(400, {
        code: 'COMMON_VALIDATION_FAILED',
        message: '입력값이 올바르지 않습니다.',
        details: [{ field: 'email', reason: '이메일 형식이 올바르지 않습니다.' }],
      }),
    );
    const { result } = renderHook(() => useSignupForm());
    fill(result, { email: 'not-an-email', password: VALID.password });

    await submit(result);

    expect(result.current.errors.email).toBe('이메일 형식이 올바르지 않습니다.');
    expect(login).not.toHaveBeenCalled();
    expect(push).not.toHaveBeenCalled();
  });

  it('shows 409 USER_EMAIL_DUPLICATED under the email field', async () => {
    vi.mocked(signup).mockRejectedValue(
      failure(409, { code: 'USER_EMAIL_DUPLICATED', message: '이미 가입된 이메일입니다.', details: [] }),
    );
    const { result } = renderHook(() => useSignupForm());
    fill(result, VALID);

    await submit(result);

    expect(result.current.errors.email).toBe('이미 가입된 이메일입니다.');
    expect(handleRequestError).not.toHaveBeenCalled();
    expect(push).not.toHaveBeenCalled();
  });

  it('sends other errors to the common handler', async () => {
    const error = failure(500, { code: 'COMMON_INTERNAL_ERROR', message: 'x', details: [] });
    vi.mocked(signup).mockRejectedValue(error);
    const { result } = renderHook(() => useSignupForm());
    fill(result, VALID);

    await submit(result);

    expect(handleRequestError).toHaveBeenCalledWith(error);
    expect(push).not.toHaveBeenCalled();
  });
});
