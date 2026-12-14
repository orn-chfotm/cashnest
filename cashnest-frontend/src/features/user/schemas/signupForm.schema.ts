import type { FormErrors } from '@/shared/lib/formErrors';

export interface SignupFormInput {
  email: string;
  password: string;
}

// skeleton: behavior is implemented in the implement step
export function validateSignupEmail(email: string): string | undefined {
  void email;
  return undefined;
}

export function validateSignupPassword(password: string): string | undefined {
  void password;
  return undefined;
}

export function validateSignupForm(values: SignupFormInput): FormErrors<SignupFormInput> {
  void values;
  return {};
}
