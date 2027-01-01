import 'server-only';
import type { ServerResult } from '@/shared/api/server';
import type { AiUsageList, Upload, UploadDetail } from '../types/upload.types';

// 골격: 테스트 검토 뒤 구현한다
const notImplemented = <T>(): Promise<T> => Promise.reject(new Error('not implemented'));

/** 첫 화면과 캘린더 '가져오기' 표시에 쓰는 업로드 목록. */
export function getUploads(): Promise<ServerResult<Upload[]>> {
  return notImplemented();
}

/** 후보 확인 화면의 첫 조회. */
export function getUploadDetail(id: number): Promise<ServerResult<UploadDetail>> {
  void id;
  return notImplemented();
}

/** 첫 화면의 AI 사용량. */
export function getAiUsages(): Promise<ServerResult<AiUsageList>> {
  return notImplemented();
}
