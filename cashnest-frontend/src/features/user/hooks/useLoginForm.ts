'use client';

import { useRouter } from 'next/navigation';
import { useState, type ChangeEvent, type FormEvent } from 'react';
import { handleFormError } from '@/shared/api/handleFormError';
import { useRequest } from '@/shared/hooks/useRequest';
import type { FormErrors } from '@/shared/lib/formErrors';
import { login } from '../api/auth.api';
import { validateLoginForm, type LoginFormInput } from '../schemas/loginForm.schema';

const INITIAL: LoginFormInput = { email: '', password: '' };
const FIELDS = ['email', 'password'] as const;

export function useLoginForm() {
  const router = useRouter();
  const [values, setValues] = useState(INITIAL);
  const [errors, setErrors] = useState<FormErrors<LoginFormInput>>({});
  const { run, isPending } = useRequest();

  const onChange = (event: ChangeEvent<HTMLInputElement>) => {
    const { name, value } = event.target;
    setValues((current) => ({ ...current, [name]: value }));
    setErrors((current) => ({ ...current, [name]: undefined }));
  };

  const onSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();

    const found = validateLoginForm(values);
    setErrors(found);
    if (Object.keys(found).length > 0) {
      return;
    }

    run(
      async () => {
        await login(values);
        router.push('/calendar');
      },
      (error) => handleFormError(error, FIELDS, setErrors),
    );
  };

  return { values, errors, onChange, onSubmit, isPending };
}
