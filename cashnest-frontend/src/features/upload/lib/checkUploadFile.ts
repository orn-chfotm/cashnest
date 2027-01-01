/** 사진 한 파일의 상한(바이트). */
export const MAX_PHOTO_BYTES = 10 * 1024 * 1024;

/** 엑셀·CSV 한 파일의 상한(바이트). */
export const MAX_SHEET_BYTES = 5 * 1024 * 1024;

/** 템플릿을 저장할 때의 파일 이름. */
export const UPLOAD_TEMPLATE_FILE_NAME = 'cashnest-upload-template.xlsx';

/**
 * 보내기 전에 확장자와 크기를 검사한다. BE 검사를 대신하지 않는다.
 *
 * @returns 거절하면 보일 문구, 보낼 수 있으면 null
 */
export function checkUploadFile(file: Pick<File, 'name' | 'size'>): string | null {
  void file;
  return null; // 골격: 테스트 검토 뒤 구현한다
}
