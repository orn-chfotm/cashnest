import type { FormErrors } from '@/shared/lib/formErrors';

export interface LoginFormInput {
  email: string;
  password: string;
}

const EMAIL_MAX = 254;
const PASSWORD_MAX = 64;

export function validateLoginForm(values: LoginFormInput): FormErrors<LoginFormInput> {
  const errors: FormErrors<LoginFormInput> = {};

  if (values.email.trim() === '') {
    errors.email = '이메일을 입력해주세요.';
  } else if (values.email.length > EMAIL_MAX) {
    errors.email = `이메일은 ${EMAIL_MAX}자 이하로 입력해주세요.`;
  }

  if (values.password === '') {
    errors.password = '비밀번호를 입력해주세요.';
  } else if (values.password.length > PASSWORD_MAX) {
    errors.password = `비밀번호는 ${PASSWORD_MAX}자 이하로 입력해주세요.`;
  }

  return errors;
}
