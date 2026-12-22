'use client';

import { useEffect, useState } from 'react';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { useRequest } from '@/shared/hooks/useRequest';
import { listCategories } from '../api/category.api';
import type { Category, CategoryType } from '../types/category.types';

// picker가 열릴 때 한 유형의 카테고리를 불러온다(P1). picker는 단계마다 마운트되므로 유형이 바뀌면
// 새로 마운트된다. 취소 플래그가 필요 없다(플래그를 두면 effect가 두 번 실행되고 useRequest가 두 번째
// 실행을 무시하는 React strict mode에서 응답이 버려진다).
export function useCategoryPicker(type: CategoryType) {
  const [categories, setCategories] = useState<Category[]>(); // 첫 응답 전에는 undefined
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
  }, []); // 마운트마다 한 번

  return { categories, failed, reload };
}
