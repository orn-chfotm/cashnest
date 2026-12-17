import type { FormErrors } from '@/shared/lib/formErrors';
import type { LedgerRequest, LedgerType } from '../types/ledger.types';
import { normalizeTag, TAG_MAX_COUNT, TAG_MAX_LENGTH, TAG_PATTERN } from './tag.schema';

export interface LedgerFormInput {
  type: LedgerType;
  categoryId: string; // '' = not selected
  amount: string;
  ledgerDate: string;
  memo: string;
  paymentMethod: string;
  tags: string[];
}

const AMOUNT_MAX = 10_000_000_000; // BE: @Max
const DATE_MIN = '2000-01-01';
const DATE_MAX = '2099-12-31';
const MEMO_MAX = 200; // BE: @Size(max = 200)
const PAYMENT_METHOD_MAX = 30; // BE: @Size(max = 30)
const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

function validateAmount(raw: string): string | undefined {
  const amount = raw.trim();
  if (amount === '') return '금액을 입력해주세요.';
  if (!/^-?\d+$/.test(amount)) return '금액은 원 단위 정수로 입력해주세요.';
  const value = Number(amount);
  if (value <= 0) return '금액은 0원보다 커야 합니다.';
  if (value > AMOUNT_MAX) return '금액은 100억 원 이하로 입력해주세요.';
  return undefined;
}

function validateLedgerDate(date: string): string | undefined {
  if (date === '') return '거래일을 입력해주세요.';
  if (!DATE_PATTERN.test(date) || date < DATE_MIN || date > DATE_MAX) {
    return '거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다.';
  }
  return undefined;
}

function validateTags(tags: string[]): string | undefined {
  if (tags.length > TAG_MAX_COUNT) return `태그는 ${TAG_MAX_COUNT}개까지 입력할 수 있습니다.`;
  for (const raw of tags) {
    const tag = normalizeTag(raw);
    if (tag === '') return '태그를 입력해주세요.';
    if (tag.length > TAG_MAX_LENGTH) return `태그는 ${TAG_MAX_LENGTH}자 이하로 입력해주세요.`;
    if (!TAG_PATTERN.test(tag)) return '태그는 한글, 영문, 숫자만 입력할 수 있습니다.';
  }
  return undefined;
}

export function validateLedgerForm(values: LedgerFormInput): FormErrors<LedgerFormInput> {
  const errors: FormErrors<LedgerFormInput> = {};

  if (values.categoryId === '') {
    errors.categoryId = '카테고리를 선택해주세요.';
  }
  const amount = validateAmount(values.amount);
  if (amount) errors.amount = amount;
  const ledgerDate = validateLedgerDate(values.ledgerDate);
  if (ledgerDate) errors.ledgerDate = ledgerDate;
  if (values.memo.trim().length > MEMO_MAX) {
    errors.memo = `메모는 ${MEMO_MAX}자 이하로 입력해주세요.`;
  }
  if (values.paymentMethod.trim().length > PAYMENT_METHOD_MAX) {
    errors.paymentMethod = `결제수단은 ${PAYMENT_METHOD_MAX}자 이하로 입력해주세요.`;
  }
  const tags = validateTags(values.tags);
  if (tags) errors.tags = tags;

  return errors;
}

const blankToNull = (value: string) => {
  const trimmed = value.trim();
  return trimmed === '' ? null : trimmed;
};

// Call only after validateLedgerForm passed
export function toLedgerRequest(values: LedgerFormInput): LedgerRequest {
  return {
    type: values.type,
    categoryId: Number(values.categoryId),
    amount: Number(values.amount.trim()),
    ledgerDate: values.ledgerDate,
    memo: blankToNull(values.memo),
    paymentMethod: blankToNull(values.paymentMethod),
    tags: values.tags.map(normalizeTag),
  };
}

// BE detail field -> form field. `tags[0]` is a tags error, the range check field is the date.
const FIELD_OF_DETAIL: Record<string, keyof LedgerFormInput> = {
  type: 'type',
  categoryId: 'categoryId',
  amount: 'amount',
  ledgerDate: 'ledgerDate',
  ledgerDateInRange: 'ledgerDate',
  isLedgerDateInRange: 'ledgerDate',
  memo: 'memo',
  paymentMethod: 'paymentMethod',
  tags: 'tags',
};

export function mapLedgerFieldErrors(details: { field: string; reason: string }[]) {
  const errors: FormErrors<LedgerFormInput> = {};
  const unmatched: string[] = [];
  details.forEach(({ field, reason }) => {
    const target = FIELD_OF_DETAIL[field.replace(/\[\d+\]$/, '')];
    if (!target) {
      unmatched.push(reason);
    } else if (!errors[target]) {
      errors[target] = reason; // first message per field
    }
  });
  return { errors, unmatched };
}
