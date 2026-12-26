'use client';

import { isAxiosError } from 'axios';
import { useState, type ChangeEvent, type FormEvent } from 'react';
import { messageOf } from '@/shared/api/errors';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { HttpStatus } from '@/shared/api/httpStatus';
import type { FailResponse } from '@/shared/api/types';
import { useAppRouter } from '@/shared/hooks/useAppRouter';
import { useRequest } from '@/shared/hooks/useRequest';
import type { FormErrors } from '@/shared/lib/formErrors';
import { notify } from '@/shared/lib/notify';
import { createLedger, updateLedger } from '../api/ledger.api';
import {
  mapLedgerFieldErrors,
  toLedgerRequest,
  validateLedgerForm,
  type LedgerFormInput,
} from '../schemas/ledgerForm.schema';
import { normalizeTag } from '../schemas/tag.schema';
import type {
  CategoryOption,
  LedgerFormStep,
  LedgerResponse,
  LedgerType,
} from '../types/ledger.types';

interface UseLedgerFormOptions {
  categories: CategoryOption[];
  ledger?: LedgerResponse; // 있으면 수정 팝업이고 초기값은 이 거래다
  selectedDate?: string | null; // 캘린더에서 선택한 날짜(+ 버튼과 "여기에 추가", Q8)
  today: string; // 서버에서 계산한 Asia/Seoul 기준 오늘 (H3)
  onSaved: (saved: LedgerResponse) => void; // `router.refresh()` 뒤에 호출
  onClose?: () => void; // 수정하던 거래가 없어졌다(404): 팝업을 닫아야 한다
  onCategoryStale?: () => void; // 고른 카테고리가 없어졌거나 맞지 않는다: 카테고리를 다시 불러온다
}

// 응답 순서에서 해당 유형의 첫 카테고리. 그 유형에 카테고리가 없으면 null (F3).
const firstOf = (categories: CategoryOption[], type: LedgerType) =>
  categories.find((category) => category.type === type) ?? null;

const errorBody = (error: unknown) => (isAxiosError<FailResponse>(error) ? error.response : undefined);

function initialValues(options: UseLedgerFormOptions): LedgerFormInput {
  const { ledger, categories, selectedDate, today } = options;
  if (ledger) {
    return {
      type: ledger.type,
      categoryId: String(ledger.categoryId),
      amount: String(ledger.amount),
      ledgerDate: ledger.ledgerDate,
      memo: ledger.memo ?? '',
      paymentMethod: ledger.paymentMethod ?? '',
      tags: ledger.tags.map((tag) => tag.name),
    };
  }
  return {
    type: 'EXPENSE',
    categoryId: String(firstOf(categories, 'EXPENSE')?.id ?? ''),
    amount: '',
    ledgerDate: selectedDate ?? today,
    memo: '',
    paymentMethod: '',
    tags: [],
  };
}

function initialCategory({ ledger, categories }: UseLedgerFormOptions): CategoryOption | null {
  if (!ledger) {
    return firstOf(categories, 'EXPENSE');
  }
  return {
    id: ledger.categoryId,
    type: ledger.type,
    name: ledger.categoryName,
    color: ledger.categoryColor,
    icon: ledger.categoryIcon,
  };
}

const isSame = (a: LedgerFormInput, b: LedgerFormInput) =>
  a.type === b.type &&
  a.categoryId === b.categoryId &&
  a.amount === b.amount &&
  a.ledgerDate === b.ledgerDate &&
  a.memo === b.memo &&
  a.paymentMethod === b.paymentMethod &&
  a.tags.length === b.tags.length &&
  a.tags.every((tag, index) => tag === b.tags[index]);

export function useLedgerForm(options: UseLedgerFormOptions) {
  const { categories, ledger, selectedDate, onSaved, onClose, onCategoryStale } = options;
  const router = useAppRouter();
  const [initial] = useState(() => initialValues(options)); // "변경됨"을 판단하는 기준 값
  const [values, setValues] = useState<LedgerFormInput>(initial);
  const [selectedCategory, setSelectedCategory] = useState(() => initialCategory(options)); // 표시용
  const [step, setStep] = useState<LedgerFormStep>('form');
  const [errors, setErrors] = useState<FormErrors<LedgerFormInput>>({});
  const [notice, setNotice] = useState<string>();
  const { run, isPending } = useRequest();

  const onChange = (event: ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => {
    const { name, value } = event.target;
    setValues((current) => ({ ...current, [name]: value }));
    setErrors((current) => ({ ...current, [name]: undefined }));
  };

  const onSelectType = (type: LedgerType) => {
    if (type === values.type) {
      return;
    }
    const first = firstOf(categories, type); // 유형을 바꾸면 그 유형의 첫 카테고리를 선택한다
    setValues((current) => ({ ...current, type, categoryId: String(first?.id ?? '') }));
    setSelectedCategory(first);
    setErrors((current) => ({ ...current, categoryId: undefined }));
  };

  // 카테고리 단계에서 고르거나 새로 등록한 카테고리. 아직 `categories`에 없을 수 있다.
  const onSelectCategory = (category: CategoryOption) => {
    setValues((current) => ({ ...current, categoryId: String(category.id) }));
    setSelectedCategory(category);
    setErrors((current) => ({ ...current, categoryId: undefined }));
    setStep('form');
  };

  const onAddTag = (tag: string) => {
    setValues((current) => ({ ...current, tags: [...current.tags, normalizeTag(tag)] }));
    setErrors((current) => ({ ...current, tags: undefined }));
  };

  const onRemoveTag = (tag: string) => {
    setValues((current) => ({ ...current, tags: current.tags.filter((item) => item !== tag) }));
    setErrors((current) => ({ ...current, tags: undefined }));
  };

  const handleSubmitError = (error: unknown) => {
    const response = errorBody(error);
    const code = response?.data?.code;

    if (response?.status === HttpStatus.NOT_FOUND && code === 'LEDGER_NOT_FOUND') {
      notify(messageOf(error));
      router.refresh();
      onClose?.();
      return;
    }
    const categoryGone =
      (response?.status === HttpStatus.NOT_FOUND && code === 'CATEGORY_NOT_FOUND') ||
      (response?.status === HttpStatus.BAD_REQUEST && code === 'LEDGER_CATEGORY_TYPE_MISMATCH');
    if (categoryGone) {
      setNotice(messageOf(error));
      setValues((current) => ({ ...current, categoryId: '' }));
      setSelectedCategory(null);
      router.refresh(); // 서버 페이지가 카테고리를 다시 불러온다
      onCategoryStale?.();
      return;
    }
    const details = response?.status === HttpStatus.BAD_REQUEST ? (response.data?.details ?? []) : [];
    if (details.length > 0) {
      const { errors: found, unmatched } = mapLedgerFieldErrors(details);
      setErrors(found);
      if (unmatched.length > 0) {
        notify(unmatched.join('\n'));
      }
      return;
    }
    handleRequestError(error);
  };

  const onSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setNotice(undefined);

    const found = validateLedgerForm(values);
    setErrors(found);
    if (Object.keys(found).length > 0) {
      return;
    }

    run(async () => {
      const request = toLedgerRequest(values);
      const saved = ledger ? await updateLedger(ledger.id, request) : await createLedger(request);
      router.refresh();
      onSaved(saved);
    }, handleSubmitError);
  };

  return {
    values,
    errors,
    notice,
    step,
    isEdit: ledger !== undefined,
    isDateFromSelection: ledger === undefined && selectedDate != null, // "선택한 날짜" 라벨 (Q8)
    isDirty: !isSame(values, initial),
    isPending,
    selectedCategory,
    showEmptyCategoryGuide:
      selectedCategory === null && categories.every((category) => category.type !== values.type),
    onChange,
    onSelectType,
    openPicker: () => setStep('category'),
    closePicker: () => setStep('form'),
    onSelectCategory,
    onAddTag,
    onRemoveTag,
    onSubmit,
  };
}
