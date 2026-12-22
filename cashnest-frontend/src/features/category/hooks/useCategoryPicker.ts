'use client';

import { useEffect, useState } from 'react';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { useRequest } from '@/shared/hooks/useRequest';
import { listCategories } from '../api/category.api';
import type { Category, CategoryType } from '../types/category.types';

// Loads the categories of one type when the picker opens (P1). The picker is mounted per step, so a new
// type means a new mount: no cancel flag is needed (and a flag would drop the answer in React strict mode,
// where the effect runs twice and useRequest ignores the second run).
export function useCategoryPicker(type: CategoryType) {
  const [categories, setCategories] = useState<Category[]>(); // undefined until the first answer
  const [failed, setFailed] = useState(false);
  const { run } = useRequest();

  const reload = () => {
    setFailed(false);
    return run(
      async () => {
        setCategories(await listCategories(type));
      },
      (error) => {
        setFailed(true);
        handleRequestError(error);
      },
    );
  };

  useEffect(() => {
    reload();
  }, []); // once per mount

  return { categories, failed, reload };
}
