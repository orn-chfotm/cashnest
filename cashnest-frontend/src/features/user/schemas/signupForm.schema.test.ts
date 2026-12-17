import { describe, expect, it } from 'vitest';
import {
  validateSignupEmail,
  validateSignupForm,
  validateSignupPassword,
  validateSignupPasswordConfirm,
} from './signupForm.schema';

const EMPTY_PASSWORD = '비밀번호를 입력해주세요.';
const LENGTH_PASSWORD = '비밀번호는 12자 이상 16자 이하로 입력해주세요.';
const PATTERN_PASSWORD =
  '비밀번호는 영문, 숫자, 특수문자를 각각 1개 이상 포함하고 공백·한글 없이 입력해주세요.';

describe('validateSignupPassword (V1)', () => {
  it('rejects an empty value', () => {
    expect(validateSignupPassword('')).toBe(EMPTY_PASSWORD);
  });

  it('rejects 11 characters and accepts 12', () => {
    expect(validateSignupPassword('Abcdefgh12!')).toBe(LENGTH_PASSWORD);
    expect(validateSignupPassword('Abcdefgh123!')).toBeUndefined();
  });

  it('accepts 16 characters and rejects 17', () => {
    expect(validateSignupPassword('Abcdefghijkl123!')).toBeUndefined();
    expect(validateSignupPassword('Abcdefghijklm123!')).toBe(LENGTH_PASSWORD);
  });

  it('rejects a value without a letter', () => {
    expect(validateSignupPassword('123456789012!')).toBe(PATTERN_PASSWORD);
  });

  it('rejects a value without a digit', () => {
    expect(validateSignupPassword('Abcdefghijkl!')).toBe(PATTERN_PASSWORD);
  });

  it('rejects a value without a special character', () => {
    expect(validateSignupPassword('Abcdefghijkl123')).toBe(PATTERN_PASSWORD);
  });

  it('rejects whitespace', () => {
    expect(validateSignupPassword('Abcdefgh 123!')).toBe(PATTERN_PASSWORD);
  });

  it('rejects Korean characters', () => {
    expect(validateSignupPassword('Abcdefgh가123!')).toBe(PATTERN_PASSWORD);
  });

  it('returns only the first failed condition (length before pattern)', () => {
    expect(validateSignupPassword('abc')).toBe(LENGTH_PASSWORD);
  });
});

describe('validateSignupEmail (V2)', () => {
  it('rejects an empty value', () => {
    expect(validateSignupEmail('')).toBe('이메일을 입력해주세요.');
  });

  it('accepts 254 characters and rejects 255', () => {
    expect(validateSignupEmail(`${'a'.repeat(242)}@example.com`)).toBeUndefined();
    expect(validateSignupEmail(`${'a'.repeat(243)}@example.com`)).toBe(
      '이메일은 254자 이하로 입력해주세요.',
    );
  });

  it('does not check the format', () => {
    expect(validateSignupEmail('not-an-email')).toBeUndefined();
  });
});

describe('validateSignupPasswordConfirm (V3)', () => {
  it('rejects an empty value', () => {
    expect(validateSignupPasswordConfirm('Abcdefgh123!', '')).toBe('비밀번호 확인을 입력해주세요.');
  });

  it('rejects a different value', () => {
    expect(validateSignupPasswordConfirm('Abcdefgh123!', 'Abcdefgh123?')).toBe(
      '비밀번호가 일치하지 않습니다.',
    );
  });

  it('treats a whitespace difference as a mismatch', () => {
    expect(validateSignupPasswordConfirm('Abcdefgh123!', 'Abcdefgh123! ')).toBe(
      '비밀번호가 일치하지 않습니다.',
    );
  });

  it('treats a case difference as a mismatch', () => {
    expect(validateSignupPasswordConfirm('Abcdefgh123!', 'abcdefgh123!')).toBe(
      '비밀번호가 일치하지 않습니다.',
    );
  });

  it('accepts an identical value', () => {
    expect(validateSignupPasswordConfirm('Abcdefgh123!', 'Abcdefgh123!')).toBeUndefined();
  });
});

describe('validateSignupForm (V1, V2, V3)', () => {
  it('returns errors only for the failed fields', () => {
    expect(
      validateSignupForm({ email: '', password: 'Abcdefgh123!', passwordConfirm: 'Abcdefgh123!' }),
    ).toEqual({
      email: '이메일을 입력해주세요.',
    });
    expect(validateSignupForm({ email: 'a@b.c', password: '', passwordConfirm: '' })).toEqual({
      password: EMPTY_PASSWORD,
      passwordConfirm: '비밀번호 확인을 입력해주세요.',
    });
  });

  it('validates the confirm field independently of the password field', () => {
    expect(validateSignupForm({ email: 'a@b.c', password: 'abc', passwordConfirm: 'abd' })).toEqual({
      password: LENGTH_PASSWORD,
      passwordConfirm: '비밀번호가 일치하지 않습니다.',
    });
  });

  it('returns no errors for valid matching values', () => {
    expect(
      validateSignupForm({ email: 'a@b.c', password: 'Abcdefgh123!', passwordConfirm: 'Abcdefgh123!' }),
    ).toEqual({});
  });
});
