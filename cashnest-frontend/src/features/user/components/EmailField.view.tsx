import type { ChangeEvent } from 'react';
import { FieldErrorView } from '@/shared/ui/FieldError.view';
import { Input } from '@/shared/ui/input';
import { Label } from '@/shared/ui/label';

interface EmailFieldViewProps {
  value: string;
  error?: string;
  onChange: (event: ChangeEvent<HTMLInputElement>) => void;
}

export function EmailFieldView({ value, error, onChange }: EmailFieldViewProps) {
  return (
    <div>
      <Label htmlFor="email" className="mb-1 text-xs font-semibold">
        이메일
      </Label>
      <Input
        id="email"
        name="email"
        value={value}
        onChange={onChange}
        autoComplete="email"
        aria-invalid={error ? true : undefined}
        placeholder="name@example.com"
        className="h-9"
      />
      <FieldErrorView message={error} />
    </div>
  );
}
