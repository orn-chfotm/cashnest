import 'server-only';
import { serverGet, type ServerResult } from '@/shared/api/server';
import type { AiUsageList, Upload, UploadDetail } from '../types/upload.types';

/** 첫 화면과 캘린더 '가져오기' 표시에 쓰는 업로드 목록. */
export function getUploads(): Promise<ServerResult<Upload[]>> {
  return serverGet<Upload[]>('/api/uploads');
}

/** 후보 확인 화면의 첫 조회. */
export function getUploadDetail(id: number): Promise<ServerResult<UploadDetail>> {
  return serverGet<UploadDetail>(`/api/uploads/${id}`);
}

/** 첫 화면의 AI 사용량. */
export function getAiUsages(): Promise<ServerResult<AiUsageList>> {
  return serverGet<AiUsageList>('/api/ai/usages');
}
