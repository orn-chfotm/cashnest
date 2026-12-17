'use client';

import { isAxiosError } from 'axios';
import { useRouter } from 'next/navigation';
import { useState } from 'react';
import { messageOf } from '@/shared/api/errors';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { HttpStatus } from '@/shared/api/httpStatus';
import type { FailResponse } from '@/shared/api/types';
import { useRequest } from '@/shared/hooks/useRequest';
import { deleteCategory } from '../api/category.api';

const SHOWN_CODES = ['CATEGORY_LAST_IN_TYPE', 'CATEGORY_IN_USE'];

export function useCategoryDelete(categoryId: number, onDone: () => void) {
  const router = useRouter();
  const [message, setMessage] = useState<string>();
  const { run, isPending } = useRequest();

  const onConfirm = () =>
    run(
      async () => {
        await deleteCategory(categoryId);
        router.refresh();
        onDone();
      },
      (error) => {
        if (
          isAxiosError<FailResponse>(error) &&
          error.response?.status === HttpStatus.CONFLICT &&
          SHOWN_CODES.includes(error.response.data?.code ?? '')
        ) {
          setMessage(messageOf(error)); // shown in the dialog, list is reloaded
          router.refresh();
          return;
        }
        handleRequestError(error);
      },
    );

  return { onConfirm, isPending, message };
}
