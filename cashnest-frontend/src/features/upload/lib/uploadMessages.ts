import type { UploadFailureCode } from '../types/upload.types';

/** `FILE_TOO_LARGE`. 계약 §6의 문구. */
export const FILE_TOO_LARGE_MESSAGE = '파일이 너무 큽니다. 사진은 10MB, 엑셀·CSV는 5MB까지 올릴 수 있습니다.';

/** `UPLOAD_FILE_TYPE_UNSUPPORTED`. 계약 §6의 문구. HEIC 안내를 포함한다. */
export const UNSUPPORTED_FILE_MESSAGE =
  '지원하지 않는 파일입니다. jpg, png, xlsx, csv, txt 파일을 올려주세요. HEIC 사진은 jpg나 png로 바꿔 올려주세요.';

/** `failureCode`별 문구. 계약 §8의 표. */
export const UPLOAD_FAILURE_MESSAGES: Record<UploadFailureCode, string> = {
  AI_UNAVAILABLE:
    'AI 응답을 받지 못했습니다. 잠시 후 다시 시도해주세요. 계속 실패하면 파일을 줄이거나 직접 입력해주세요.',
  COLUMNS_NOT_RECOGNIZED: '열을 알아보지 못했습니다. 템플릿을 내려받아 옮겨 적은 뒤 다시 올려주세요.',
  SERVER_STOPPED: '서버가 중단되어 처리하지 못했습니다. 파일을 다시 올려주세요.',
  PROCESSING_ERROR: '처리하는 중 오류가 발생했습니다. 파일을 다시 올려주세요.',
};

/** 429 `AI_USAGE_LIMIT_EXCEEDED`에 다시 쓸 수 있는 시각과 함께 보인다. */
export const TEMPLATE_STILL_ALLOWED_MESSAGE = '템플릿은 계속 올릴 수 있습니다';

/** `duplicateCheck`가 `FAILED`일 때의 안내. */
export const DUPLICATE_CHECK_FAILED_MESSAGE = 'AI로 중복 확인을 마치지 못했습니다';

/** `UNCHECKED` 행의 고정 안내. 서버가 보낸 `reason`이 null이다. */
export const DUPLICATE_UNCHECKED_MESSAGE = '중복 여부를 확인하지 못했습니다. 직접 비교해 주세요.';
