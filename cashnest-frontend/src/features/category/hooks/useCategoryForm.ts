'use client';

import { useRouter } from 'next/navigation';
import { useState, type ChangeEvent, type FormEvent } from 'react';
import { handleFormError } from '@/shared/api/handleFormError';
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
  type: CategoryType; // screen type: used for create only, an update never changes the type
  category?: Category; // present = edit
  onDone: (saved: Category) => void; // the saved category: the ledger popup's picker selects a newly created one
}

export function useCategoryForm({ type, category, onDone }: UseCategoryFormOptions) {
  const router = useRouter();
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

  // The native color picker returns lowercase #rrggbb: keep the state uppercase.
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
