'use client';

import { isAxiosError } from 'axios';
import { useRouter } from 'next/navigation';
import { useEffect, useState } from 'react';
import { messageOf } from '@/shared/api/errors';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { HttpStatus } from '@/shared/api/httpStatus';
import type { FailResponse } from '@/shared/api/types';
import { useRequest } from '@/shared/hooks/useRequest';
import { deleteCategory, getLedgerCount } from '../api/category.api';
import type { Category, CategoryDeleteOptions, LedgerAction } from '../types/category.types';

// The state of the ledger usage changed under the dialog: start again from the count lookup
const RESTART_CODES = ['CATEGORY_IN_USE', 'CATEGORY_MOVE_TARGET_NOT_FOUND'];

interface UseCategoryDeleteParams {
  categoryId: number;
  candidates: Category[]; // other categories of the same type
  onDone: () => void;
}

export function useCategoryDelete({ categoryId, candidates, onDone }: UseCategoryDeleteParams) {
  const router = useRouter();
  const [count, setCount] = useState<number>();
  const [tab, setTab] = useState<LedgerAction>('MOVE');
  const [pickedTargetId, setPickedTargetId] = useState<number>();
  const [confirming, setConfirming] = useState(false); // warning box of "delete together"
  const [message, setMessage] = useState<string>();
  const lookup = useRequest();
  const deletion = useRequest();

  // Chosen target if it is still in the list, otherwise the first one
  const targetId = candidates.some((c) => c.id === pickedTargetId) ? pickedTargetId : candidates[0]?.id;

  const loadCount = () =>
    lookup.run(async () => {
      const result = await getLedgerCount(categoryId);
      setCount(result.ledgerCount);
    });

  useEffect(() => {
    void loadCount();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [categoryId]);

  const selectTab = (next: LedgerAction) => {
    setTab(next);
    setConfirming(false);
  };

  const restart = () => {
    setCount(undefined);
    setTab('MOVE');
    setPickedTargetId(undefined);
    setConfirming(false);
    void loadCount();
  };

  const sendDelete = (options?: CategoryDeleteOptions) =>
    deletion.run(
      async () => {
        if (options) {
          await deleteCategory(categoryId, options);
        } else {
          await deleteCategory(categoryId); // no ledgers: no query
        }
        router.refresh();
        onDone();
      },
      (error) => {
        if (
          isAxiosError<FailResponse>(error) &&
          (error.response?.status === HttpStatus.CONFLICT || error.response?.status === HttpStatus.NOT_FOUND) &&
          error.response.data?.message
        ) {
          setMessage(messageOf(error));
          router.refresh(); // reload the list
          if (RESTART_CODES.includes(error.response.data.code)) {
            restart();
          }
          return;
        }
        handleRequestError(error);
      },
    );

  // The execute button of the current step
  const onExecute = () => {
    setMessage(undefined);
    if (count === 0) {
      void sendDelete();
    } else if (tab === 'MOVE') {
      void sendDelete({ ledgerAction: 'MOVE', targetCategoryId: targetId });
    } else {
      setConfirming(true);
    }
  };

  const onBack = () => setConfirming(false);

  const onFinalDelete = () => {
    setMessage(undefined);
    void sendDelete({ ledgerAction: 'DELETE' });
  };

  return {
    count,
    tab,
    selectTab,
    targetId,
    selectTarget: setPickedTargetId,
    confirming,
    onExecute,
    onBack,
    onFinalDelete,
    isPending: deletion.isPending,
    message,
  };
}
