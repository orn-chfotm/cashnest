import { cn } from '@/shared/lib/utils';
import { UPLOAD_STATUS_LABELS } from '../lib/uploadListFormat';
import { DUPLICATE_CHECK_FAILED_MESSAGE, UPLOAD_FAILURE_MESSAGES } from '../lib/uploadMessages';
import type { Upload, UploadStatus } from '../types/upload.types';

const BADGE_CLASSES: Record<UploadStatus, string> = {
  QUEUED: 'border-dotted border-slate-500 bg-slate-100 text-slate-700',
  PROCESSING: 'border-blue-300 bg-blue-100 text-blue-900',
  READY: 'border-blue-300 bg-blue-100 text-blue-900',
  FAILED: 'border-red-700 bg-red-50 text-red-700',
};

function summarize({ candidateCount, errorCount, duplicateCount }: Upload): string {
  if (!candidateCount) {
    return '거래를 찾지 못했습니다';
  }
  const parts = [`${candidateCount.toLocaleString('ko-KR')}건`];
  if (errorCount) {
    parts.push(`오류 ${errorCount.toLocaleString('ko-KR')}`);
  }
  if (duplicateCount) {
    parts.push(`중복 ${duplicateCount.toLocaleString('ko-KR')}`);
  }
  return parts.join(' · ');
}

function describe(upload: Upload): string {
  switch (upload.status) {
    case 'QUEUED':
      return '앞 작업이 끝나면 시작합니다.';
    case 'PROCESSING':
      return '몇 분 걸릴 수 있습니다. 다른 화면을 써도 됩니다.';
    case 'READY':
      return summarize(upload);
    case 'FAILED':
      return UPLOAD_FAILURE_MESSAGES[upload.failureCode ?? 'PROCESSING_ERROR'];
  }
}

// 업로드 한 건의 상태 표시와 설명
export function UploadStatusView({ upload }: { upload: Upload }) {
  return (
    <div className="flex flex-wrap items-center gap-x-1.5 gap-y-0.5">
      <span className={cn('rounded-md border px-1.5 py-px text-xs font-bold whitespace-nowrap', BADGE_CLASSES[upload.status])}>
        {UPLOAD_STATUS_LABELS[upload.status]}
      </span>
      <span className="text-xs text-muted-foreground">{describe(upload)}</span>
      {upload.duplicateCheck === 'FAILED' && (
        <span className="basis-full text-xs text-amber-800">{DUPLICATE_CHECK_FAILED_MESSAGE}</span>
      )}
    </div>
  );
}
