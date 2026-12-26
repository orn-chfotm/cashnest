'use client';

import { isAxiosError } from 'axios';
import { useEffect, useState } from 'react';
import { messageOf } from '@/shared/api/errors';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { HttpStatus } from '@/shared/api/httpStatus';
import type { FailResponse } from '@/shared/api/types';
import { useAppRouter } from '@/shared/hooks/useAppRouter';
import { useRequest } from '@/shared/hooks/useRequest';
import { deleteCategory, getLedgerCount } from '../api/category.api';
import type { Category, CategoryDeleteOptions, LedgerAction } from '../types/category.types';

// dialog가 열려 있는 동안 거래 사용 상태가 바뀌었다. 거래 수 조회부터 다시 시작한다
const RESTART_CODES = ['CATEGORY_IN_USE', 'CATEGORY_MOVE_TARGET_NOT_FOUND'];

interface UseCategoryDeleteParams {
  categoryId: number;
  candidates: Category[]; // 같은 유형의 다른 카테고리
  onDone: () => void;
}

export function useCategoryDelete({ categoryId, candidates, onDone }: UseCategoryDeleteParams) {
  const router = useAppRouter();
  const [count, setCount] = useState<number>();
  const [tab, setTab] = useState<LedgerAction>('MOVE');
  const [pickedTargetId, setPickedTargetId] = useState<number>();
  const [confirming, setConfirming] = useState(false); // "함께 삭제" 경고 상자
  const [message, setMessage] = useState<string>();
  const lookup = useRequest();
  const deletion = useRequest();

  // 고른 대상이 아직 목록에 있으면 그것을, 없으면 첫 번째를 쓴다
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
          await deleteCategory(categoryId); // 거래가 없으면 쿼리를 보내지 않는다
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
          router.refresh(); // 목록을 다시 불러온다
          if (RESTART_CODES.includes(error.response.data.code)) {
            restart();
          }
          return;
        }
        handleRequestError(error);
      },
    );

  // 현재 단계의 실행 버튼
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
