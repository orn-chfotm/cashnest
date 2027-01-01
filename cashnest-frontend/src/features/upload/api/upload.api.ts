import { api } from '@/shared/api/client';
import type { SuccessResponse } from '@/shared/api/types';
import type {
  AiUsage,
  AiUsageList,
  Upload,
  UploadDetail,
  UploadRequestOptions,
  UploadSaveItem,
  UploadSaveRequest,
  UploadSaveResponse,
} from '../types/upload.types';

/** 템플릿 xlsx를 받는다. 실패 본문도 Blob이라 화면에는 기본 문구가 보인다. */
export async function downloadUploadTemplate(): Promise<Blob> {
  const response = await api.get<Blob>('/api/uploads/template', { responseType: 'blob' });
  return response.data;
}

/** 파일 1개를 접수한다. */
export async function createUpload(file: File): Promise<Upload> {
  const form = new FormData();
  form.append('file', file);
  // Content-Type은 넣지 않는다. 경계 문자열은 브라우저가 넣는다
  const response = await api.post<SuccessResponse<Upload>>('/api/uploads', form);
  return response.data.data;
}

/** 내 업로드 목록을 조회한다. */
export async function fetchUploads(options?: UploadRequestOptions): Promise<Upload[]> {
  const response = await api.get<SuccessResponse<Upload[]>>('/api/uploads', options);
  return response.data.data;
}

/** 확인 대기 업로드의 후보를 조회한다. */
export async function fetchUploadDetail(id: number): Promise<UploadDetail> {
  const response = await api.get<SuccessResponse<UploadDetail>>(`/api/uploads/${id}`);
  return response.data.data;
}

/** 순서 대기·처리 중인 업로드를 취소한다. */
export async function cancelUpload(id: number): Promise<void> {
  await api.post(`/api/uploads/${id}/cancel`);
}

/** 확인 대기 결과를 버리거나 실패 항목을 지운다. */
export async function discardUpload(id: number): Promise<void> {
  await api.delete(`/api/uploads/${id}`);
}

/** 확인한 거래를 한 번에 저장한다. `items`의 순서가 저장 실패의 오류 위치가 된다. */
export async function saveUpload(id: number, items: UploadSaveItem[]): Promise<UploadSaveResponse> {
  const request: UploadSaveRequest = { items };
  const response = await api.post<SuccessResponse<UploadSaveResponse>>(`/api/uploads/${id}/ledgers`, request);
  return response.data.data;
}

/** 기능별 AI 사용량을 조회한다. */
export async function fetchAiUsages(options?: UploadRequestOptions): Promise<AiUsage[]> {
  const response = await api.get<SuccessResponse<AiUsageList>>('/api/ai/usages', options);
  return response.data.data.items;
}
