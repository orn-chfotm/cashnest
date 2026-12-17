'use client';

import { isAxiosError } from 'axios';
import { useRouter } from 'next/navigation';
import { useState, type ChangeEvent, type FormEvent } from 'react';
import { messageOf } from '@/shared/api/errors';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { HttpStatus } from '@/shared/api/httpStatus';
import type { FailResponse } from '@/shared/api/types';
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
  ledger?: LedgerResponse; // present = edit popup, initial values are this ledger
  selectedDate?: string | null; // date selected in the calendar (the + button and "add here", Q8)
  today: string; // Asia/Seoul today computed on the server (H3)
  onSaved: (saved: LedgerResponse) => void; // after router.refresh()
  onClose?: () => void; // the edited ledger is gone (404): the popup must close
  onCategoryStale?: () => void; // the chosen category is gone or mismatched: reload categories
}

// First category of the type in the response order. null when the type has none (F3).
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
  const router = useRouter();
  const [initial] = useState(() => initialValues(options)); // the values "changed" is judged against
  const [values, setValues] = useState<LedgerFormInput>(initial);
  const [selectedCategory, setSelectedCategory] = useState(() => initialCategory(options)); // display only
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
    const first = firstOf(categories, type); // changing the type selects the first category of that type
    setValues((current) => ({ ...current, type, categoryId: String(first?.id ?? '') }));
    setSelectedCategory(first);
    setErrors((current) => ({ ...current, categoryId: undefined }));
  };

  // Chosen or newly registered in the category step. It may not be in `categories` yet.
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
      router.refresh(); // the server page loads the categories again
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
    isDateFromSelection: ledger === undefined && selectedDate != null, // the "선택한 날짜" label (Q8)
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
