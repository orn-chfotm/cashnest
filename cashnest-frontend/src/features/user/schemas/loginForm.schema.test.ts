import { describe, expect, it } from 'vitest';
import { validateLoginForm } from './loginForm.schema';

describe('validateLoginForm (V3)', () => {
  it('rejects an empty email', () => {
    expect(validateLoginForm({ email: '', password: 'admin' }).email).toBe('이메일을 입력해주세요.');
  });

  it('accepts a 254 character email and rejects 255', () => {
    expect(validateLoginForm({ email: `${'a'.repeat(242)}@example.com`, password: 'p' }).email).toBeUndefined();
    expect(validateLoginForm({ email: `${'a'.repeat(243)}@example.com`, password: 'p' }).email).toBe(
      '이메일은 254자 이하로 입력해주세요.',
    );
  });

  it('rejects an empty password', () => {
    expect(validateLoginForm({ email: 'admin', password: '' }).password).toBe('비밀번호를 입력해주세요.');
  });

  it('accepts a 64 character password and rejects 65', () => {
    expect(validateLoginForm({ email: 'admin', password: 'a'.repeat(64) }).password).toBeUndefined();
    expect(validateLoginForm({ email: 'admin', password: 'a'.repeat(65) }).password).toBe(
      '비밀번호는 64자 이하로 입력해주세요.',
    );
  });

  it('does not apply the signup rules (admin is allowed)', () => {
    expect(validateLoginForm({ email: 'admin', password: 'admin' })).toEqual({});
  });
});
