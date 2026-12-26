'use client';

import { isAxiosError } from 'axios';
import { messageOf } from '@/shared/api/errors';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { HttpStatus } from '@/shared/api/httpStatus';
import type { FailResponse } from '@/shared/api/types';
import { useAppRouter } from '@/shared/hooks/useAppRouter';
import { useRequest } from '@/shared/hooks/useRequest';
import { notify } from '@/shared/lib/notify';
import { deleteLedger } from '../api/ledger.api';

export function useLedgerDelete(ledgerId: number, onClose: () => void) {
  const router = useAppRouter();
  const { run, isPending } = useRequest();

  const onDelete = () =>
    run(
      async () => {
        await deleteLedger(ledgerId);
        router.refresh();
        onClose();
      },
      (error) => {
        if (
          isAxiosError<FailResponse>(error) &&
          error.response?.status === HttpStatus.NOT_FOUND &&
          error.response.data?.code === 'LEDGER_NOT_FOUND'
        ) {
          notify(messageOf(error)); // 이미 없는 거래: 팝업을 닫고 새 목록을 보여준다
          router.refresh();
          onClose();
          return;
        }
        handleRequestError(error);
      },
    );

  return { onDelete, isPending };
}
