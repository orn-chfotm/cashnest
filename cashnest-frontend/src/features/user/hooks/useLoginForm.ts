'use client';

import type { ChangeEvent, FormEvent } from 'react';
import type { FormErrors } from '@/shared/lib/formErrors';
import type { LoginFormInput } from '../schemas/loginForm.schema';

// skeleton: behavior is implemented in the implement step
export function useLoginForm() {
  const values: LoginFormInput = { email: '', password: '' };
  const errors: FormErrors<LoginFormInput> = {};
  const onChange = (event: ChangeEvent<HTMLInputElement>) => {
    void event;
  };
  const onSubmit = (event: FormEvent<HTMLFormElement>) => {
    void event;
  };

  return { values, errors, onChange, onSubmit, isPending: false };
}
