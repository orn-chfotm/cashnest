'use client';

import { useState, type ChangeEvent } from 'react';
import { FieldErrorView } from '@/shared/ui/FieldError.view';
import { Input } from '@/shared/ui/input';
import { Label } from '@/shared/ui/label';

interface PasswordFieldViewProps {
  value: string;
  error?: string;
  onChange: (event: ChangeEvent<HTMLInputElement>) => void;
  autoComplete: string;
  name?: string;
  label?: string;
}

export function PasswordFieldView({
  value,
  error,
  onChange,
  autoComplete,
  name = 'password',
  label = '비밀번호',
}: PasswordFieldViewProps) {
  const [visible, setVisible] = useState(false);

  return (
    <div>
      <Label htmlFor={name} className="mb-1 text-xs font-semibold">
        {label}
      </Label>
      <div className="relative">
        <Input
          id={name}
          name={name}
          type={visible ? 'text' : 'password'}
          value={value}
          onChange={onChange}
          autoComplete={autoComplete}
          aria-invalid={error ? true : undefined}
          placeholder="••••••••"
          className="h-9 pr-14"
        />
        <button
          type="button"
          aria-label={`${label} ${visible ? '숨기기' : '보기'}`}
          onClick={() => setVisible((current) => !current)}
          className="absolute inset-y-0 right-2 text-xs text-muted-foreground"
        >
          {visible ? '숨기기' : '보기'}
        </button>
      </div>
      <FieldErrorView message={error} />
    </div>
  );
}
