'use client';

import { isAxiosError } from 'axios';
import { useRouter } from 'next/navigation';
import { useState, type ChangeEvent, type FormEvent } from 'react';
import { handleFormError } from '@/shared/api/handleFormError';
import { HttpStatus } from '@/shared/api/httpStatus';
import type { FailResponse } from '@/shared/api/types';
import { useRequest } from '@/shared/hooks/useRequest';
import type { FormErrors } from '@/shared/lib/formErrors';
import { login, signup } from '../api/auth.api';
import { toSignupRequest, validateSignupForm, type SignupFormInput } from '../schemas/signupForm.schema';

const INITIAL: SignupFormInput = { email: '', password: '', passwordConfirm: '' };
const FIELDS = ['email', 'password'] as const;

export function useSignupForm() {
  const router = useRouter();
  const [values, setValues] = useState(INITIAL);
  const [errors, setErrors] = useState<FormErrors<SignupFormInput>>({});
  const { run, isPending } = useRequest();

  const onChange = (event: ChangeEvent<HTMLInputElement>) => {
    const { name, value } = event.target;
    setValues((current) => ({ ...current, [name]: value }));
    setErrors((current) => ({ ...current, [name]: undefined }));
  };

  const onError = (error: unknown) => {
    if (
      isAxiosError<FailResponse>(error) &&
      error.response?.status === HttpStatus.CONFLICT &&
      error.response.data?.code === 'USER_EMAIL_DUPLICATED'
    ) {
      setErrors({ email: error.response.data.message });
      return;
    }
    handleFormError(error, FIELDS, setErrors);
  };

  const onSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();

    const found = validateSignupForm(values);
    setErrors(found);
    if (Object.keys(found).length > 0) {
      return;
    }

    run(async () => {
      const request = toSignupRequest(values);
      await signup(request);
      await login(request);
      router.push('/calendar');
    }, onError);
  };

  return { values, errors, onChange, onSubmit, isPending };
}
