import { FILE_TOO_LARGE_MESSAGE, UNSUPPORTED_FILE_MESSAGE } from './uploadMessages';

/** 사진 한 파일의 상한(바이트). */
export const MAX_PHOTO_BYTES = 10 * 1024 * 1024;

/** 엑셀·CSV 한 파일의 상한(바이트). */
export const MAX_SHEET_BYTES = 5 * 1024 * 1024;

/** 템플릿을 저장할 때의 파일 이름. */
export const UPLOAD_TEMPLATE_FILE_NAME = 'cashnest-upload-template.xlsx';

// txt의 상한은 BE의 multipart 파일 상한(10MB)과 같다
const MAX_BYTES_BY_EXTENSION = new Map<string, number>([
  ['jpg', MAX_PHOTO_BYTES],
  ['jpeg', MAX_PHOTO_BYTES],
  ['png', MAX_PHOTO_BYTES],
  ['xlsx', MAX_SHEET_BYTES],
  ['csv', MAX_SHEET_BYTES],
  ['txt', MAX_PHOTO_BYTES],
]);

/**
 * 보내기 전에 확장자와 크기를 검사한다. BE 검사를 대신하지 않는다.
 *
 * @returns 거절하면 보일 문구, 보낼 수 있으면 null
 */
export function checkUploadFile(file: Pick<File, 'name' | 'size'>): string | null {
  const dot = file.name.lastIndexOf('.');
  const extension = dot < 0 ? '' : file.name.slice(dot + 1).toLowerCase();
  const maxBytes = MAX_BYTES_BY_EXTENSION.get(extension);

  if (maxBytes === undefined) {
    return UNSUPPORTED_FILE_MESSAGE;
  }
  return file.size > maxBytes ? FILE_TOO_LARGE_MESSAGE : null;
}
