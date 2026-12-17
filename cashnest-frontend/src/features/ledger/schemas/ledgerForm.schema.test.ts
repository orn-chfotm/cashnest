import { describe, expect, it } from 'vitest';
import {
  mapLedgerFieldErrors,
  toLedgerRequest,
  validateLedgerForm,
  type LedgerFormInput,
} from './ledgerForm.schema';

const VALID: LedgerFormInput = {
  type: 'EXPENSE',
  categoryId: '1',
  amount: '12000',
  ledgerDate: '2026-12-01',
  memo: '',
  paymentMethod: '',
  tags: [],
};

const check = (patch: Partial<LedgerFormInput>) => validateLedgerForm({ ...VALID, ...patch });

describe('validateLedgerForm', () => {
  it('has no error for a valid form', () => {
    expect(validateLedgerForm(VALID)).toEqual({});
  });

  it('requires a category', () => {
    expect(check({ categoryId: '' }).categoryId).toBe('카테고리를 선택해주세요.');
  });

  describe('amount (L2)', () => {
    it('requires a value', () => {
      expect(check({ amount: '' }).amount).toBe('금액을 입력해주세요.');
      expect(check({ amount: '  ' }).amount).toBe('금액을 입력해주세요.');
    });

    it('rejects 0 and negatives, accepts 1', () => {
      expect(check({ amount: '0' }).amount).toBe('금액은 0원보다 커야 합니다.');
      expect(check({ amount: '-1' }).amount).toBe('금액은 0원보다 커야 합니다.');
      expect(check({ amount: '1' }).amount).toBeUndefined();
    });

    it('accepts 10,000,000,000 and rejects 10,000,000,001', () => {
      expect(check({ amount: '10000000000' }).amount).toBeUndefined();
      expect(check({ amount: '10000000001' }).amount).toBe('금액은 100억 원 이하로 입력해주세요.');
    });

    it('rejects decimals and non-numbers', () => {
      expect(check({ amount: '12000.5' }).amount).toBe('금액은 원 단위 정수로 입력해주세요.');
      expect(check({ amount: 'abc' }).amount).toBe('금액은 원 단위 정수로 입력해주세요.');
    });
  });

  describe('ledgerDate (L2)', () => {
    it('requires a value', () => {
      expect(check({ ledgerDate: '' }).ledgerDate).toBe('거래일을 입력해주세요.');
    });

    it('accepts 2000-01-01 and 2099-12-31', () => {
      expect(check({ ledgerDate: '2000-01-01' }).ledgerDate).toBeUndefined();
      expect(check({ ledgerDate: '2099-12-31' }).ledgerDate).toBeUndefined();
    });

    it('rejects 1999-12-31 and 2100-01-01', () => {
      const message = '거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다.';
      expect(check({ ledgerDate: '1999-12-31' }).ledgerDate).toBe(message);
      expect(check({ ledgerDate: '2100-01-01' }).ledgerDate).toBe(message);
    });
  });

  it('accepts a 200 character memo and rejects 201', () => {
    expect(check({ memo: 'a'.repeat(200) }).memo).toBeUndefined();
    expect(check({ memo: 'a'.repeat(201) }).memo).toBe('메모는 200자 이하로 입력해주세요.');
  });

  it('accepts a 30 character payment method and rejects 31', () => {
    expect(check({ paymentMethod: 'a'.repeat(30) }).paymentMethod).toBeUndefined();
    expect(check({ paymentMethod: 'a'.repeat(31) }).paymentMethod).toBe('결제수단은 30자 이하로 입력해주세요.');
  });

  describe('tags', () => {
    const ten = Array.from({ length: 10 }, (_, index) => `t${index}`);

    it('accepts 10 tags and rejects 11', () => {
      expect(check({ tags: ten }).tags).toBeUndefined();
      expect(check({ tags: [...ten, 'extra'] }).tags).toBe('태그는 10개까지 입력할 수 있습니다.');
    });

    it('accepts a 20 character tag and rejects 21', () => {
      expect(check({ tags: ['a'.repeat(20)] }).tags).toBeUndefined();
      expect(check({ tags: ['a'.repeat(21)] }).tags).toBe('태그는 20자 이하로 입력해주세요.');
    });

    it('rejects a tag with a special character', () => {
      expect(check({ tags: ['ok', 'a b'] }).tags).toBe('태그는 한글, 영문, 숫자만 입력할 수 있습니다.');
    });
  });
});

describe('toLedgerRequest', () => {
  it('converts the strings to the request shape', () => {
    expect(
      toLedgerRequest({
        type: 'INCOME',
        categoryId: '3',
        amount: ' 12000 ',
        ledgerDate: '2026-12-01',
        memo: ' 점심 ',
        paymentMethod: ' 카드 ',
        tags: ['점심', '회사'],
      }),
    ).toEqual({
      type: 'INCOME',
      categoryId: 3,
      amount: 12000,
      ledgerDate: '2026-12-01',
      memo: '점심',
      paymentMethod: '카드',
      tags: ['점심', '회사'],
    });
  });

  it('sends null for a blank memo and payment method', () => {
    const request = toLedgerRequest({ ...VALID, memo: '   ', paymentMethod: '' });
    expect(request.memo).toBeNull();
    expect(request.paymentMethod).toBeNull();
  });
});

describe('mapLedgerFieldErrors (F5)', () => {
  it('maps the first message per field, tags[n] to tags and the range field to ledgerDate', () => {
    expect(
      mapLedgerFieldErrors([
        { field: 'tags[0]', reason: 'A' },
        { field: 'tags[1]', reason: 'B' },
        { field: 'amount', reason: 'C' },
        { field: 'amount', reason: 'D' },
        { field: 'ledgerDateInRange', reason: 'E' },
        { field: 'memo', reason: 'G' },
      ]),
    ).toEqual({ errors: { tags: 'A', amount: 'C', ledgerDate: 'E', memo: 'G' }, unmatched: [] });
  });

  it('collects reasons of unknown fields', () => {
    expect(mapLedgerFieldErrors([{ field: 'weird', reason: 'F' }])).toEqual({ errors: {}, unmatched: ['F'] });
  });
});
