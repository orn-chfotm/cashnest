import { describe, expect, it } from 'vitest';
import {
  DUPLICATE_CHECK_FAILED_MESSAGE,
  DUPLICATE_UNCHECKED_MESSAGE,
  FILE_TOO_LARGE_MESSAGE,
  TEMPLATE_STILL_ALLOWED_MESSAGE,
  UNSUPPORTED_FILE_MESSAGE,
  UPLOAD_FAILURE_MESSAGES,
} from './uploadMessages';

describe('upload messages', () => {
  it('has the file rejection messages of the API contract', () => {
    expect(FILE_TOO_LARGE_MESSAGE).toBe(
      '파일이 너무 큽니다. 사진은 10MB, 엑셀·CSV는 5MB까지 올릴 수 있습니다.',
    );
    expect(UNSUPPORTED_FILE_MESSAGE).toBe(
      '지원하지 않는 파일입니다. jpg, png, xlsx, csv, txt 파일을 올려주세요. HEIC 사진은 jpg나 png로 바꿔 올려주세요.',
    );
  });

  it('has a message for each failureCode as in the API contract', () => {
    expect(UPLOAD_FAILURE_MESSAGES).toEqual({
      AI_UNAVAILABLE:
        'AI 응답을 받지 못했습니다. 잠시 후 다시 시도해주세요. 계속 실패하면 파일을 줄이거나 직접 입력해주세요.',
      COLUMNS_NOT_RECOGNIZED:
        '열을 알아보지 못했습니다. 템플릿을 내려받아 옮겨 적은 뒤 다시 올려주세요.',
      SERVER_STOPPED: '서버가 중단되어 처리하지 못했습니다. 파일을 다시 올려주세요.',
      PROCESSING_ERROR: '처리하는 중 오류가 발생했습니다. 파일을 다시 올려주세요.',
    });
  });

  it('says that the template can still be uploaded after the AI usage limit', () => {
    expect(TEMPLATE_STILL_ALLOWED_MESSAGE).toBe('템플릿은 계속 올릴 수 있습니다');
  });

  it('has the duplicate check notices', () => {
    expect(DUPLICATE_CHECK_FAILED_MESSAGE).toBe('AI로 중복 확인을 마치지 못했습니다');
    expect(DUPLICATE_UNCHECKED_MESSAGE).toBe('중복 여부를 확인하지 못했습니다. 직접 비교해 주세요.');
  });
});
