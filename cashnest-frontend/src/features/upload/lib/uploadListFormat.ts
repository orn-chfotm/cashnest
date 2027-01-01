import type { Upload, UploadSourceType, UploadStatus } from '../types/upload.types';

// Asia/Seoul은 DST가 없어 UTC+9로 고정이다. 서버와 브라우저의 표시가 같다
const KST_OFFSET_MS = 9 * 60 * 60 * 1000;

export const UPLOAD_SOURCE_LABELS: Record<UploadSourceType, string> = {
  TEMPLATE: '템플릿',
  SPREADSHEET: '엑셀·CSV',
  RECEIPT: '사진',
  TEXT: '글',
};

export const UPLOAD_STATUS_LABELS: Record<UploadStatus, string> = {
  QUEUED: '순서 대기',
  PROCESSING: '처리 중',
  READY: '확인 대기',
  FAILED: '실패',
};

/** 순서 대기나 처리 중이라 상태가 저절로 바뀔 수 있는 업로드. */
export function isActiveUpload(upload: Upload): boolean {
  return upload.status === 'QUEUED' || upload.status === 'PROCESSING';
}

/** 캘린더 '가져오기'에 보이는 건수: 확인 대기와 실패. */
export function countUploadsToCheck(uploads: Upload[]): number {
  return uploads.filter((upload) => upload.status === 'READY' || upload.status === 'FAILED').length;
}

/** AI 안내 문구를 보일 결과인지. 템플릿은 AI가 중복을 판단했을 때(`DONE`)만 해당한다. */
export function needsAiNotice(upload: Upload): boolean {
  return upload.status === 'READY' && (upload.sourceType !== 'TEMPLATE' || upload.duplicateCheck === 'DONE');
}

function toSeoulIso(instant: string): string {
  return new Date(new Date(instant).getTime() + KST_OFFSET_MS).toISOString();
}

function toMonthDay(iso: string): string {
  return `${Number(iso.slice(5, 7))}월 ${Number(iso.slice(8, 10))}일`;
}

/** 올린 시각: `12-29 14:02` */
export function formatUploadedAt(instant: string): string {
  const iso = toSeoulIso(instant);
  return `${iso.slice(5, 10)} ${iso.slice(11, 16)}`;
}

/** 보관 기한: `1월 5일` */
export function formatExpiryDate(instant: string): string {
  return toMonthDay(toSeoulIso(instant));
}

/** 횟수를 다시 쓸 수 있는 시각: `12월 30일 00:00` */
export function formatResetAt(instant: string): string {
  const iso = toSeoulIso(instant);
  return `${toMonthDay(iso)} ${iso.slice(11, 16)}`;
}
