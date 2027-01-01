import type {
  AiUsage,
  Upload,
  UploadDetail,
  UploadRequestOptions,
  UploadSaveItem,
  UploadSaveResponse,
} from '../types/upload.types';

// 골격: 테스트 검토 뒤 구현한다
const notImplemented = <T>(): Promise<T> => Promise.reject(new Error('not implemented'));

/** 템플릿 xlsx를 받는다. 실패 본문도 Blob이라 화면에는 기본 문구가 보인다. */
export function downloadUploadTemplate(): Promise<Blob> {
  return notImplemented();
}

/** 파일 1개를 접수한다. */
export function createUpload(file: File): Promise<Upload> {
  void file;
  return notImplemented();
}

/** 내 업로드 목록을 조회한다. */
export function fetchUploads(options?: UploadRequestOptions): Promise<Upload[]> {
  void options;
  return notImplemented();
}

/** 확인 대기 업로드의 후보를 조회한다. */
export function fetchUploadDetail(id: number): Promise<UploadDetail> {
  void id;
  return notImplemented();
}

/** 순서 대기·처리 중인 업로드를 취소한다. */
export function cancelUpload(id: number): Promise<void> {
  void id;
  return notImplemented();
}

/** 확인 대기 결과를 버리거나 실패 항목을 지운다. */
export function discardUpload(id: number): Promise<void> {
  void id;
  return notImplemented();
}

/** 확인한 거래를 한 번에 저장한다. `items`의 순서가 저장 실패의 오류 위치가 된다. */
export function saveUpload(id: number, items: UploadSaveItem[]): Promise<UploadSaveResponse> {
  void id;
  void items;
  return notImplemented();
}

/** 기능별 AI 사용량을 조회한다. */
export function fetchAiUsages(options?: UploadRequestOptions): Promise<AiUsage[]> {
  void options;
  return notImplemented();
}
