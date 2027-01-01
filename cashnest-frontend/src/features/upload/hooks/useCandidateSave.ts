'use client';

import { isAxiosError } from 'axios';
import { useState } from 'react';
import { messageOf } from '@/shared/api/errors';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { HttpStatus } from '@/shared/api/httpStatus';
import type { FailResponse } from '@/shared/api/types';
import { useAppRouter } from '@/shared/hooks/useAppRouter';
import { useRequest } from '@/shared/hooks/useRequest';
import { discardUpload, saveUpload } from '../api/upload.api';
import type { CandidateItem, CandidateServerError } from '../lib/candidateRows';
import { mapSaveErrors, toSaveBatch } from '../lib/candidateSave';
import type { UploadErrorCode } from '../types/upload.types';

export interface UploadSaveFailure {
  rejected: boolean; // 서버가 거절해 한 건도 저장되지 않은 것이 확실한지
  messages: string[];
}

const codeOf = (error: unknown) =>
  isAxiosError<FailResponse>(error) ? (error.response?.data?.code as UploadErrorCode | undefined) : undefined;

/** 저장 확인 창, 저장, 버리기. */
export function useCandidateSave(
  uploadId: number,
  items: CandidateItem[],
  addSaveErrors: (byRow: Map<number, CandidateServerError[]>) => void,
) {
  const router = useAppRouter();
  const saving = useRequest();
  const discarding = useRequest();
  const [confirming, setConfirming] = useState(false);
  const [confirmingDiscard, setConfirmingDiscard] = useState(false);
  const [failure, setFailure] = useState<UploadSaveFailure | null>(null);
  const [goneMessage, setGoneMessage] = useState<string | null>(null);
  const [finished, setFinished] = useState(false); // 저장하거나 버려서 화면을 떠나는 중

  const save = () => {
    setConfirming(false);
    setFailure(null);
    const batch = toSaveBatch(items);
    saving.run(
      async () => {
        await saveUpload(uploadId, batch.items);
        setFinished(true);
        router.push('/calendar');
      },
      (error) => {
        const response = isAxiosError<FailResponse>(error) ? error.response : undefined;
        if (response?.status === HttpStatus.UNAUTHORIZED) {
          handleRequestError(error);
          return;
        }
        const code = codeOf(error);
        if (code === 'UPLOAD_NOT_FOUND') {
          setGoneMessage(messageOf(error));
          return;
        }
        const { byRow, others } = mapSaveErrors(response?.data?.details ?? [], batch.rows);
        addSaveErrors(byRow);
        setFailure({
          rejected: response !== undefined && response.status < HttpStatus.INTERNAL_SERVER_ERROR,
          // 행에 표시할 수 있으면 행마다 이유를 보이고, 아니면 대표 문구를 보인다
          messages: others.length > 0 || byRow.size > 0 ? others : [messageOf(error)],
        });
        if (code === 'CATEGORY_NOT_FOUND') {
          router.refresh(); // 카테고리를 다시 불러온다. 고친 내용은 화면 상태에 남는다
        }
      },
    );
  };

  const discard = () => {
    setConfirmingDiscard(false);
    discarding.run(
      async () => {
        await discardUpload(uploadId);
        setFinished(true);
        router.push('/uploads');
      },
      (error) => {
        if (codeOf(error) === 'UPLOAD_NOT_FOUND') {
          setGoneMessage(messageOf(error));
          return;
        }
        handleRequestError(error);
      },
    );
  };

  return {
    confirming,
    openConfirm: () => setConfirming(true),
    closeConfirm: () => setConfirming(false),
    save,
    isSaving: saving.isPending,
    confirmingDiscard,
    openDiscard: () => setConfirmingDiscard(true),
    closeDiscard: () => setConfirmingDiscard(false),
    discard,
    isDiscarding: discarding.isPending,
    failure,
    goneMessage,
    finished,
  };
}

export type CandidateSave = ReturnType<typeof useCandidateSave>;
