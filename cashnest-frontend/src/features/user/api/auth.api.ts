import type { LoginRequest, SignupRequest, SignupResponse } from '../types/user.types';

// skeleton: behavior is implemented after the test review
export async function signup(values: SignupRequest): Promise<SignupResponse> {
  void values;
  return { id: 0, email: '' };
}

export async function login(values: LoginRequest): Promise<void> {
  void values;
}

export async function logout(): Promise<void> {}
