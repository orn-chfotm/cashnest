'use client';

import { useState, type ChangeEvent, type FormEvent } from 'react';
import { handleFormError } from '@/shared/api/handleFormError';
import { useAppRouter } from '@/shared/hooks/useAppRouter';
import { useRequest } from '@/shared/hooks/useRequest';
import type { FormErrors } from '@/shared/lib/formErrors';
import { createCategory, updateCategory } from '../api/category.api';
import {
  toCategoryCreateRequest,
  toCategoryUpdateRequest,
  validateCategoryForm,
  type CategoryFormInput,
} from '../schemas/categoryForm.schema';
import type { Category, CategoryIcon, CategoryType } from '../types/category.types';

const FIELDS = ['name', 'color', 'icon'] as const;

interface UseCategoryFormOptions {
  type: CategoryType; // 화면의 유형: 생성에서만 쓰며, 수정은 유형을 바꾸지 않는다
  category?: Category; // 있으면 수정
  onDone: (saved: Category) => void; // 저장된 카테고리: 거래 팝업의 picker가 새로 만든 것을 선택한다
}

export function useCategoryForm({ type, category, onDone }: UseCategoryFormOptions) {
  const router = useAppRouter();
  const [values, setValues] = useState<CategoryFormInput>({
    name: category?.name ?? '',
    color: category?.color ?? '',
    icon: category?.icon ?? '',
  });
  const [errors, setErrors] = useState<FormErrors<CategoryFormInput>>({});
  const { run, isPending } = useRequest();

  const onChange = (event: ChangeEvent<HTMLInputElement>) => {
    setValues((current) => ({ ...current, name: event.target.value }));
    setErrors((current) => ({ ...current, name: undefined }));
  };

  // 기본 색상 선택기는 소문자 #rrggbb를 돌려준다. state는 대문자로 유지한다.
  const onSelectColor = (color: string) => {
    setValues((current) => ({ ...current, color: color.toUpperCase() }));
    setErrors((current) => ({ ...current, color: undefined }));
  };

  const onSelectIcon = (icon: CategoryIcon) => {
    setValues((current) => ({ ...current, icon }));
    setErrors((current) => ({ ...current, icon: undefined }));
  };

  const onSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();

    const found = validateCategoryForm(values);
    setErrors(found);
    if (Object.keys(found).length > 0) {
      return;
    }

    run(
      async () => {
        const saved = category
          ? await updateCategory(category.id, toCategoryUpdateRequest(values))
          : await createCategory(toCategoryCreateRequest(type, values));
        router.refresh();
        onDone(saved);
      },
      (error) => handleFormError(error, FIELDS, setErrors),
    );
  };

  return { values, errors, onChange, onSelectColor, onSelectIcon, onSubmit, isPending };
}
