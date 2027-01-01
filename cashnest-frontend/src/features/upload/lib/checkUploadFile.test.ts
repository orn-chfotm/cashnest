import { describe, expect, it } from 'vitest';
import { checkUploadFile, UPLOAD_TEMPLATE_FILE_NAME } from './checkUploadFile';

const TOO_LARGE = '파일이 너무 큽니다. 사진은 10MB, 엑셀·CSV는 5MB까지 올릴 수 있습니다.';
const UNSUPPORTED =
  '지원하지 않는 파일입니다. jpg, png, xlsx, csv, txt 파일을 올려주세요. HEIC 사진은 jpg나 png로 바꿔 올려주세요.';

describe('checkUploadFile', () => {
  it.each(['a.jpg', 'a.jpeg', 'a.png', 'a.JPG'])('accepts a photo of exactly 10MB: %s', (name) => {
    expect(checkUploadFile({ name, size: 10_485_760 })).toBeNull();
  });

  it.each(['a.jpg', 'a.jpeg', 'a.png', 'a.PNG'])('rejects a photo 1 byte over 10MB: %s', (name) => {
    expect(checkUploadFile({ name, size: 10_485_761 })).toBe(TOO_LARGE);
  });

  it.each(['a.xlsx', 'a.csv', 'a.CSV'])('accepts a sheet of exactly 5MB: %s', (name) => {
    expect(checkUploadFile({ name, size: 5_242_880 })).toBeNull();
  });

  it.each(['a.xlsx', 'a.csv', 'a.XLSX'])('rejects a sheet 1 byte over 5MB: %s', (name) => {
    expect(checkUploadFile({ name, size: 5_242_881 })).toBe(TOO_LARGE);
  });

  // 계약 §8은 txt도 받는다. 크기 제한은 BE의 multipart 파일 상한(10MB)이다
  it('accepts a txt file up to 10MB and rejects 1 byte over', () => {
    expect(checkUploadFile({ name: 'a.txt', size: 10_485_760 })).toBeNull();
    expect(checkUploadFile({ name: 'a.txt', size: 10_485_761 })).toBe(TOO_LARGE);
  });

  it.each(['a.heic', 'a.heif', 'a.HEIC'])('tells to convert HEIC to jpg or png: %s', (name) => {
    expect(checkUploadFile({ name, size: 100 })).toBe(UNSUPPORTED);
  });

  it.each(['a.pdf', 'a.xls', 'a.gif', 'a.jpg.exe', 'jpg', 'a.'])('rejects other extensions: %s', (name) => {
    expect(checkUploadFile({ name, size: 100 })).toBe(UNSUPPORTED);
  });

  it('uses the last extension of the name', () => {
    expect(checkUploadFile({ name: '12월.내역.csv', size: 100 })).toBeNull();
  });

  it('names the saved template like the BE file', () => {
    expect(UPLOAD_TEMPLATE_FILE_NAME).toBe('cashnest-upload-template.xlsx');
  });
});
