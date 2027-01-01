import type { UploadFailureCode } from '../types/upload.types';

// 골격: 문구는 테스트 검토 뒤 채운다

/** `FILE_TOO_LARGE`. 계약 §6의 문구. */
export const FILE_TOO_LARGE_MESSAGE: string = '';

/** `UPLOAD_FILE_TYPE_UNSUPPORTED`. 계약 §6의 문구. HEIC 안내를 포함한다. */
export const UNSUPPORTED_FILE_MESSAGE: string = '';

/** `failureCode`별 문구. 계약 §8의 표. */
export const UPLOAD_FAILURE_MESSAGES: Record<UploadFailureCode, string> = {
  AI_UNAVAILABLE: '',
  COLUMNS_NOT_RECOGNIZED: '',
  SERVER_STOPPED: '',
  PROCESSING_ERROR: '',
};

/** 429 `AI_USAGE_LIMIT_EXCEEDED`에 다시 쓸 수 있는 시각과 함께 보인다. */
export const TEMPLATE_STILL_ALLOWED_MESSAGE: string = '';

/** `duplicateCheck`가 `FAILED`일 때의 안내. */
export const DUPLICATE_CHECK_FAILED_MESSAGE: string = '';

/** `UNCHECKED` 행의 고정 안내. 서버가 보낸 `reason`이 null이다. */
export const DUPLICATE_UNCHECKED_MESSAGE: string = '';
