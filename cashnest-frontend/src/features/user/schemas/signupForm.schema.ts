import type { FormErrors } from '@/shared/lib/formErrors';
import type { SignupRequest } from '../types/user.types';

export interface SignupFormInput {
  email: string;
  password: string;
  passwordConfirm: string;
}

export function validateSignupPasswordConfirm(password: string, passwordConfirm: string): string | undefined {
  if (passwordConfirm === '') {
    return '비밀번호 확인을 입력해주세요.';
  }
  if (passwordConfirm !== password) {
    return '비밀번호가 일치하지 않습니다.';
  }
  return undefined;
}

export function toSignupRequest(values: SignupFormInput): SignupRequest {
  return { email: values.email, password: values.password };
}

const EMAIL_MAX = 254;
const PASSWORD_MIN = 12;
const PASSWORD_MAX = 16;
const PRINTABLE_ASCII_WITHOUT_SPACE = /^[\x21-\x7E]+$/;

export function validateSignupEmail(email: string): string | undefined {
  if (email.trim() === '') {
    return '이메일을 입력해주세요.';
  }
  if (email.length > EMAIL_MAX) {
    return `이메일은 ${EMAIL_MAX}자 이하로 입력해주세요.`;
  }
  return undefined;
}

export function validateSignupPassword(password: string): string | undefined {
  if (password === '') {
    return '비밀번호를 입력해주세요.';
  }
  if (password.length < PASSWORD_MIN || password.length > PASSWORD_MAX) {
    return `비밀번호는 ${PASSWORD_MIN}자 이상 ${PASSWORD_MAX}자 이하로 입력해주세요.`;
  }
  const valid =
    PRINTABLE_ASCII_WITHOUT_SPACE.test(password) &&
    /[A-Za-z]/.test(password) &&
    /[0-9]/.test(password) &&
    /[^A-Za-z0-9]/.test(password);
  if (!valid) {
    return '비밀번호는 영문, 숫자, 특수문자를 각각 1개 이상 포함하고 공백·한글 없이 입력해주세요.';
  }
  return undefined;
}

export function validateSignupForm(values: SignupFormInput): FormErrors<SignupFormInput> {
  const errors: FormErrors<SignupFormInput> = {};
  const email = validateSignupEmail(values.email);
  const password = validateSignupPassword(values.password);
  if (email) {
    errors.email = email;
  }
  if (password) {
    errors.password = password;
  }
  const passwordConfirm = validateSignupPasswordConfirm(values.password, values.passwordConfirm);
  if (passwordConfirm) {
    errors.passwordConfirm = passwordConfirm;
  }
  return errors;
}
