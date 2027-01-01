import { describe, expect, it } from 'vitest';
import type { Upload } from '../types/upload.types';
import {
  countUploadsToCheck,
  formatExpiryDate,
  formatResetAt,
  formatUploadedAt,
  isActiveUpload,
  needsAiNotice,
} from './uploadListFormat';

const upload = (values: Partial<Upload>): Upload => ({
  id: 1,
  fileName: 'a.csv',
  sourceType: 'SPREADSHEET',
  status: 'READY',
  failureCode: null,
  candidateCount: 1,
  errorCount: 0,
  duplicateCount: 0,
  duplicateCheck: 'DONE',
  createdAt: '2026-12-29T05:02:00Z',
  finishedAt: null,
  expiresAt: null,
  ...values,
});

describe('uploadListFormat', () => {
  it('순서 대기와 처리 중만 진행 중이다', () => {
    expect(
      (['QUEUED', 'PROCESSING', 'READY', 'FAILED'] as const).map((status) => isActiveUpload(upload({ status }))),
    ).toEqual([true, true, false, false]);
  });

  it('확인할 건수는 READY와 FAILED를 합친 수다', () => {
    const list = (['QUEUED', 'PROCESSING', 'READY', 'FAILED', 'READY'] as const).map((status) => upload({ status }));

    expect(countUploadsToCheck(list)).toBe(3);
    expect(countUploadsToCheck([])).toBe(0);
  });

  it('AI 안내는 READY 결과에 보이고 템플릿은 중복 확인이 DONE일 때만 보인다', () => {
    expect(needsAiNotice(upload({}))).toBe(true);
    expect(needsAiNotice(upload({ sourceType: 'RECEIPT', duplicateCheck: 'NOT_NEEDED' }))).toBe(true);
    expect(needsAiNotice(upload({ sourceType: 'TEMPLATE', duplicateCheck: 'DONE' }))).toBe(true);
    expect(needsAiNotice(upload({ sourceType: 'TEMPLATE', duplicateCheck: 'NOT_NEEDED' }))).toBe(false);
    expect(needsAiNotice(upload({ sourceType: 'TEMPLATE', duplicateCheck: 'FAILED' }))).toBe(false);
    expect(needsAiNotice(upload({ status: 'FAILED' }))).toBe(false);
    expect(needsAiNotice(upload({ status: 'PROCESSING' }))).toBe(false);
  });

  it('시각은 Asia/Seoul로 보인다', () => {
    expect(formatUploadedAt('2026-12-29T05:02:00Z')).toBe('12-29 14:02');
    expect(formatUploadedAt('2026-12-31T15:05:00Z')).toBe('01-01 00:05');
    expect(formatExpiryDate('2027-01-04T15:00:00Z')).toBe('1월 5일');
    expect(formatResetAt('2026-12-29T15:00:00Z')).toBe('12월 30일 00:00');
  });
});
