'use client';

import { useRequest } from '@/shared/hooks/useRequest';
import { downloadUploadTemplate } from '../api/upload.api';
import { UPLOAD_TEMPLATE_FILE_NAME } from '../lib/checkUploadFile';

/** 템플릿을 받아 파일로 저장한다. 실패 본문은 Blob이라 공통 처리가 기본 문구를 보인다. */
export function useUploadTemplate() {
  const { run, isPending } = useRequest();

  const onDownload = () =>
    run(async () => {
      const url = URL.createObjectURL(await downloadUploadTemplate());
      const link = document.createElement('a');
      link.href = url;
      link.download = UPLOAD_TEMPLATE_FILE_NAME;
      link.click();
      URL.revokeObjectURL(url);
    });

  return { onDownload, isDownloading: isPending };
}
