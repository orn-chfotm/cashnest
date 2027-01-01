'use client';

import { isAxiosError } from 'axios';
import { useState } from 'react';
import { DEFAULT_MESSAGE, messageOf } from '@/shared/api/errors';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { HttpStatus } from '@/shared/api/httpStatus';
import { useRequest } from '@/shared/hooks/useRequest';
import { createUpload, fetchAiUsages } from '../api/upload.api';
import { checkUploadFile } from '../lib/checkUploadFile';
import { errorCodeOf, handleSilentError } from '../lib/uploadErrors';
import { formatResetAt } from '../lib/uploadListFormat';
import { TEMPLATE_STILL_ALLOWED_MESSAGE } from '../lib/uploadMessages';
import type { AiUsage, Upload } from '../types/upload.types';

const ONE_FILE_MESSAGE = '한 번에 파일 1개만 올릴 수 있습니다.';

interface UploadFileOptions {
  addUpload: (upload: Upload) => void;
  reload: () => Promise<void>;
  refreshUsages: () => Promise<AiUsage[] | null>;
}

const findScanUsage = (usages: AiUsage[]) => usages.find((usage) => usage.feature === 'UPLOAD_SCAN');

/** 파일 접수. 접수 오류는 alert이 아니라 `error`로 돌려 파일 선택 자리에 보인다. 자동으로 다시 보내지 않는다. */
export function useUploadFile({ addUpload, reload, refreshUsages }: UploadFileOptions) {
  const [error, setError] = useState<string | null>(null);
  const { run, isPending } = useRequest();

  const showError = async (failure: unknown, before: AiUsage[]) => {
    if (!isAxiosError(failure) || failure.response?.status === HttpStatus.UNAUTHORIZED) {
      handleRequestError(failure);
      return;
    }
    const code = errorCodeOf(failure);
    // 응답이 없거나 BE의 응답이 아닌 5xx면 접수됐을 수도 있다
    if (!failure.response || (!code && failure.response.status >= HttpStatus.INTERNAL_SERVER_ERROR)) {
      await reload().catch(handleSilentError);
      await refreshUsages();
      setError(DEFAULT_MESSAGE);
      return;
    }
    if (code === 'AI_USAGE_LIMIT_EXCEEDED') {
      const usage = findScanUsage((await refreshUsages()) ?? before);
      const when = usage ? ` ${formatResetAt(usage.resetAt)}부터 다시 쓸 수 있습니다.` : '';
      setError(`${messageOf(failure)}${when} ${TEMPLATE_STILL_ALLOWED_MESSAGE}.`);
      return;
    }
    setError(messageOf(failure));
  };

  const onSelectFiles = (files: File[]) => {
    const [file] = files;
    if (!file || isPending) {
      return;
    }
    const rejected = files.length > 1 ? ONE_FILE_MESSAGE : checkUploadFile(file);
    if (rejected) {
      setError(rejected);
      return;
    }
    void run(async () => {
      setError(null);
      let usages: AiUsage[] = [];
      try {
        // 토큰이 만료됐으면 파일을 보내기 전에 이 작은 요청에서 재발급된다
        usages = await fetchAiUsages();
        addUpload(await createUpload(file));
      } catch (failure) {
        await showError(failure, usages);
      }
    });
  };

  return { error, isSending: isPending, onSelectFiles };
}
