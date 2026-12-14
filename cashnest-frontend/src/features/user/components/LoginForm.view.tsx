'use client';

import { Button } from '@/shared/ui/button';
import { useLoginForm } from '../hooks/useLoginForm';
import { AuthShellView } from './AuthShell.view';
import { EmailFieldView } from './EmailField.view';
import { PasswordFieldView } from './PasswordField.view';

export function LoginFormView() {
  const { values, errors, onChange, onSubmit, isPending } = useLoginForm();

  return (
    <AuthShellView active="login" tagline="소비를 기록하고, AI 피드백으로 돌아보세요.">
      <form onSubmit={onSubmit} noValidate className="space-y-3">
        <EmailFieldView value={values.email} error={errors.email} onChange={onChange} />
        <PasswordFieldView
          value={values.password}
          error={errors.password}
          onChange={onChange}
          autoComplete="current-password"
        />
        <Button type="submit" disabled={isPending} className="mt-2 h-10 w-full text-sm font-semibold">
          {isPending ? '로그인 중...' : '로그인'}
        </Button>
      </form>
    </AuthShellView>
  );
}
