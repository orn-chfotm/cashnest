'use client';

import type { ChangeEvent, FormEvent } from 'react';
import type { FormErrors } from '@/shared/lib/formErrors';
import type { SignupFormInput } from '../schemas/signupForm.schema';

// skeleton: behavior is implemented in the implement step
export function useSignupForm() {
  const values: SignupFormInput = { email: '', password: '' };
  const errors: FormErrors<SignupFormInput> = {};
  const onChange = (event: ChangeEvent<HTMLInputElement>) => {
    void event;
  };
  const onSubmit = (event: FormEvent<HTMLFormElement>) => {
    void event;
  };

  return { values, errors, onChange, onSubmit, isPending: false };
}
