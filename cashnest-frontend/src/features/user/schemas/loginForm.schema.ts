import type { FormErrors } from '@/shared/lib/formErrors';

export interface LoginFormInput {
  email: string;
  password: string;
}

// skeleton: behavior is implemented in the implement step
export function validateLoginForm(values: LoginFormInput): FormErrors<LoginFormInput> {
  void values;
  return {};
}
