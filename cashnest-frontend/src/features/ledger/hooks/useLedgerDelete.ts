'use client';

import { isAxiosError } from 'axios';
import { useRouter } from 'next/navigation';
import { messageOf } from '@/shared/api/errors';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { HttpStatus } from '@/shared/api/httpStatus';
import type { FailResponse } from '@/shared/api/types';
import { useRequest } from '@/shared/hooks/useRequest';
import { notify } from '@/shared/lib/notify';
import { deleteLedger } from '../api/ledger.api';

export function useLedgerDelete(ledgerId: number, onClose: () => void) {
  const router = useRouter();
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
          notify(messageOf(error)); // already gone: close the popup and show the fresh list
          router.refresh();
          onClose();
          return;
        }
        handleRequestError(error);
      },
    );

  return { onDelete, isPending };
}
