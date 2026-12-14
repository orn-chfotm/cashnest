import { api } from '@/shared/api/client';
import type { SuccessResponse } from '@/shared/api/types';
import type { LoginRequest, SignupRequest, SignupResponse } from '../types/user.types';
import { ensureCsrfCookie } from './csrf.api';

export async function signup(values: SignupRequest): Promise<SignupResponse> {
  await ensureCsrfCookie();
  const response = await api.post<SuccessResponse<SignupResponse>>('/api/auth/signup', values);
  return response.data.data;
}

export async function login(values: LoginRequest): Promise<void> {
  await ensureCsrfCookie();
  await api.post('/api/auth/login', values); // 204, tokens are stored by Set-Cookie
}

export async function logout(): Promise<void> {
  await api.post('/api/auth/logout');
  window.location.assign('/login');
}
