import { act, renderHook } from '@testing-library/react';
import { AxiosError, type AxiosResponse } from 'axios';
import type { ChangeEvent, FormEvent } from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { login } from '../api/auth.api';
import { useLoginForm } from './useLoginForm';

const push = vi.fn();

vi.mock('next/navigation', () => ({ useRouter: () => ({ push }) }));
vi.mock('../api/auth.api', () => ({ signup: vi.fn(), login: vi.fn(), logout: vi.fn() }));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));

const VALID = { email: 'admin', password: 'admin' };

function failure(status: number, data: object) {
  return new AxiosError('failed', 'ERR_BAD_REQUEST', undefined, undefined, {
    status,
    data,
  } as AxiosResponse);
}

function fill(result: { current: ReturnType<typeof useLoginForm> }, values: typeof VALID) {
  act(() => {
    result.current.onChange({ target: { name: 'email', value: values.email } } as ChangeEvent<HTMLInputElement>);
  });
  act(() => {
    result.current.onChange({ target: { name: 'password', value: values.password } } as ChangeEvent<HTMLInputElement>);
  });
}

async function submit(result: { current: ReturnType<typeof useLoginForm> }) {
  await act(async () => {
    result.current.onSubmit({ preventDefault: vi.fn() } as unknown as FormEvent<HTMLFormElement>);
  });
}

describe('useLoginForm (H2)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('does not request when validation fails', async () => {
    const { result } = renderHook(() => useLoginForm());
    fill(result, { email: '', password: '' });

    await submit(result);

    expect(login).not.toHaveBeenCalled();
    expect(result.current.errors.email).toBe('이메일을 입력해주세요.');
    expect(result.current.errors.password).toBe('비밀번호를 입력해주세요.');
  });

  it('calls login and moves to /', async () => {
    vi.mocked(login).mockResolvedValue();
    const { result } = renderHook(() => useLoginForm());
    fill(result, VALID);

    await submit(result);

    expect(login).toHaveBeenCalledWith(VALID);
    expect(push).toHaveBeenCalledWith('/calendar');
  });

  it('sends 401 to the common handler and does not make a field error', async () => {
    const error = failure(401, {
      code: 'AUTH_INVALID_CREDENTIALS',
      message: '이메일 또는 비밀번호가 올바르지 않습니다.',
      details: [],
    });
    vi.mocked(login).mockRejectedValue(error);
    const { result } = renderHook(() => useLoginForm());
    fill(result, VALID);

    await submit(result);

    expect(handleRequestError).toHaveBeenCalledWith(error);
    expect(result.current.errors).toEqual({});
    expect(push).not.toHaveBeenCalled();
  });

  it('shows 400 details under the matching field', async () => {
    vi.mocked(login).mockRejectedValue(
      failure(400, {
        code: 'COMMON_VALIDATION_FAILED',
        message: '입력값이 올바르지 않습니다.',
        details: [{ field: 'password', reason: '비밀번호는 64자 이하로 입력해주세요.' }],
      }),
    );
    const { result } = renderHook(() => useLoginForm());
    fill(result, VALID);

    await submit(result);

    expect(result.current.errors.password).toBe('비밀번호는 64자 이하로 입력해주세요.');
    expect(push).not.toHaveBeenCalled();
  });
});
