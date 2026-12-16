import { describe, expect, it } from 'vitest';
import {
  toCategoryCreateRequest,
  toCategoryUpdateRequest,
  validateCategoryForm,
  type CategoryFormInput,
} from './categoryForm.schema';

const VALID: CategoryFormInput = { name: '배달', color: '#EF4444', icon: 'PIZZA' };

describe('validateCategoryForm name (F4)', () => {
  it('rejects an empty name', () => {
    expect(validateCategoryForm({ ...VALID, name: '' }).name).toBe('카테고리 이름을 입력해주세요.');
  });

  it('rejects a whitespace-only name', () => {
    expect(validateCategoryForm({ ...VALID, name: '   ' }).name).toBe('카테고리 이름을 입력해주세요.');
  });

  it('accepts a 1 character name', () => {
    expect(validateCategoryForm({ ...VALID, name: '가' }).name).toBeUndefined();
  });

  it('accepts a 20 character name', () => {
    expect(validateCategoryForm({ ...VALID, name: '가'.repeat(20) }).name).toBeUndefined();
  });

  it('rejects a 21 character name', () => {
    expect(validateCategoryForm({ ...VALID, name: '가'.repeat(21) }).name).toBe(
      '카테고리 이름은 20자 이하로 입력해주세요.',
    );
  });

  it('accepts 22 characters when trimming leaves 20', () => {
    expect(validateCategoryForm({ ...VALID, name: ` ${'가'.repeat(20)} ` }).name).toBeUndefined();
  });
});

describe('validateCategoryForm color and icon (F4)', () => {
  it('rejects an unselected color', () => {
    expect(validateCategoryForm({ ...VALID, color: '' }).color).toBe('색상을 선택해주세요.');
  });

  it('rejects a malformed color with the format message', () => {
    expect(validateCategoryForm({ ...VALID, color: '#FFF' }).color).toBe('색상 형식이 올바르지 않습니다.');
    expect(validateCategoryForm({ ...VALID, color: 'red' }).color).toBe('색상 형식이 올바르지 않습니다.');
    expect(validateCategoryForm({ ...VALID, color: '#GGGGGG' }).color).toBe('색상 형식이 올바르지 않습니다.');
    expect(validateCategoryForm({ ...VALID, color: '#EF44445' }).color).toBe('색상 형식이 올바르지 않습니다.');
  });

  it('accepts a lowercase HEX after uppercase conversion', () => {
    expect(validateCategoryForm({ ...VALID, color: '#7a3e9d' }).color).toBeUndefined();
  });

  it('rejects an unselected icon', () => {
    expect(validateCategoryForm({ ...VALID, icon: '' }).icon).toBe('아이콘을 선택해주세요.');
  });

  it('returns no errors for a valid form', () => {
    expect(validateCategoryForm(VALID)).toEqual({});
  });

  it('reports every invalid field at once', () => {
    expect(validateCategoryForm({ name: '', color: '', icon: '' })).toEqual({
      name: '카테고리 이름을 입력해주세요.',
      color: '색상을 선택해주세요.',
      icon: '아이콘을 선택해주세요.',
    });
  });
});

describe('request conversion (F3)', () => {
  it('builds a create request with the screen type and a trimmed name', () => {
    expect(toCategoryCreateRequest('EXPENSE', { name: '  배달 ', color: '#EF4444', icon: 'PIZZA' })).toEqual({
      type: 'EXPENSE',
      name: '배달',
      color: '#EF4444',
      icon: 'PIZZA',
    });
  });

  it('builds an update request without type', () => {
    expect(toCategoryUpdateRequest({ name: '배달', color: '#3B82F6', icon: 'CAR' })).toEqual({
      name: '배달',
      color: '#3B82F6',
      icon: 'CAR',
    });
  });

  it('uppercases a lowercase color in the request', () => {
    expect(toCategoryUpdateRequest({ name: '배달', color: '#7a3e9d', icon: 'CAR' }).color).toBe('#7A3E9D');
  });
});
