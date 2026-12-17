import { describe, expect, it } from 'vitest';
import { canCreateTag, isSameTag, normalizeTag, validateTag } from './tag.schema';

const SUGGESTION = { id: 1, name: 'Lunch', usageCount: 3, lastUsedAt: '2026-12-14T03:30:00Z' };

describe('normalizeTag, isSameTag', () => {
  it('trims and normalizes to NFC', () => {
    expect(normalizeTag('  회사  ')).toBe('회사');
    expect(normalizeTag('한')).toBe('한');
  });

  it('compares ignoring case', () => {
    expect(isSameTag('Lunch', 'lunch')).toBe(true);
    expect(isSameTag('점심', '회사')).toBe(false);
  });
});

describe('validateTag (T1)', () => {
  it('rejects an empty value', () => {
    expect(validateTag('', [])).toBe('태그를 입력해주세요.');
    expect(validateTag('   ', [])).toBe('태그를 입력해주세요.');
  });

  it('accepts 20 characters and rejects 21', () => {
    expect(validateTag('a'.repeat(20), [])).toBeUndefined();
    expect(validateTag('a'.repeat(21), [])).toBe('태그는 20자 이하로 입력해주세요.');
  });

  it('rejects spaces, special characters and bare jamo', () => {
    const message = '태그는 한글, 영문, 숫자만 입력할 수 있습니다.';
    expect(validateTag('점심 식사', [])).toBe(message);
    expect(validateTag('a!', [])).toBe(message);
    expect(validateTag('ㅋㅋ', [])).toBe(message);
    expect(validateTag('점심12ab', [])).toBeUndefined();
  });

  it('rejects a duplicate ignoring case', () => {
    expect(validateTag('lunch', ['Lunch'])).toBe('이미 추가한 태그입니다.');
  });

  it('allows the 10th tag and rejects the 11th', () => {
    const nine = Array.from({ length: 9 }, (_, index) => `t${index}`);
    expect(validateTag('new', nine)).toBeUndefined();
    expect(validateTag('new', [...nine, 'ten'])).toBe('태그는 10개까지 입력할 수 있습니다.');
  });
});

describe('canCreateTag (T3)', () => {
  it('is true for a valid new name without a same-name suggestion', () => {
    expect(canCreateTag('회식', [], [])).toBe(true);
  });

  it('is false when a suggestion has the same name ignoring case', () => {
    expect(canCreateTag('lunch', [], [SUGGESTION])).toBe(false);
  });

  it('is false for a rule error', () => {
    expect(canCreateTag('a!', [], [])).toBe(false);
  });
});
