'use client';

import { Button } from '@/shared/ui/button';
import { useSignupForm } from '../hooks/useSignupForm';
import { AuthShellView } from './AuthShell.view';
import { EmailFieldView } from './EmailField.view';
import { PasswordFieldView } from './PasswordField.view';

export function SignupFormView() {
  const { values, errors, onChange, onSubmit, isPending } = useSignupForm();

  return (
    <AuthShellView active="signup" tagline="이메일 하나로 바로 시작합니다.">
      <form onSubmit={onSubmit} noValidate className="space-y-3">
        <EmailFieldView value={values.email} error={errors.email} onChange={onChange} />
        <PasswordFieldView
          value={values.password}
          error={errors.password}
          onChange={onChange}
          autoComplete="new-password"
        />
        <PasswordFieldView
          name="passwordConfirm"
          label="비밀번호 확인"
          value={values.passwordConfirm}
          error={errors.passwordConfirm}
          onChange={onChange}
          autoComplete="new-password"
        />
        <div className="rounded-md bg-blue-50 px-2.5 py-2 text-xs text-muted-foreground">
          <b className="mb-0.5 block text-primary">비밀번호 규칙</b>
          12자 이상 16자 이하, 영문, 숫자, 특수문자를 각각 1개 이상 포함하고 공백·한글 없이 입력해주세요.
        </div>
        <Button type="submit" disabled={isPending} className="mt-2 h-10 w-full text-sm font-semibold">
          {isPending ? '가입 중...' : '가입하기'}
        </Button>
      </form>
    </AuthShellView>
  );
}
