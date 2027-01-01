// API 계약 §8(업로드)과 §7(AI 사용량)의 요청·응답 타입. 필드 이름은 BE 그대로 쓴다.

// 거래 도메인을 import하지 않고 같은 모양을 여기서 선언한다(구조 규칙 3)
export type UploadLedgerType = 'INCOME' | 'EXPENSE';

/** 후보 확인 화면이 카테고리에서 필요로 하는 형태. `app/`에서 조립해 넘긴다. */
export interface UploadCategoryOption {
  id: number;
  type: UploadLedgerType;
  name: string;
  color: string; // #RRGGBB 대문자 HEX
  icon: string; // 아이콘 코드
}

export type UploadStatus = 'QUEUED' | 'PROCESSING' | 'READY' | 'FAILED';

export type UploadSourceType = 'TEMPLATE' | 'SPREADSHEET' | 'RECEIPT' | 'TEXT';

export type UploadFailureCode =
  | 'AI_UNAVAILABLE'
  | 'COLUMNS_NOT_RECOGNIZED'
  | 'SERVER_STOPPED'
  | 'PROCESSING_ERROR';

export type DuplicateCheck = 'NOT_NEEDED' | 'DONE' | 'FAILED';

/** `UploadResponse`: 접수 응답과 목록의 항목. */
export interface Upload {
  id: number;
  fileName: string;
  sourceType: UploadSourceType;
  status: UploadStatus;
  failureCode: UploadFailureCode | null; // FAILED일 때만
  candidateCount: number | null; // 아래 네 값은 READY일 때만
  errorCount: number | null;
  duplicateCount: number | null;
  duplicateCheck: DuplicateCheck | null;
  createdAt: string; // ISO-8601 UTC
  finishedAt: string | null; // READY와 FAILED에만
  expiresAt: string | null; // READY와 FAILED에만
}

export type CandidateField = 'type' | 'ledgerDate' | 'amount' | 'categoryId' | 'memo' | 'paymentMethod';

export interface CandidateError {
  field: CandidateField;
  reason: string;
}

export type DuplicateStatus = 'SUSPECTED' | 'UNCHECKED';

export type DuplicateSource = 'LEDGER' | 'FILE';

export interface DuplicateMatch {
  source: DuplicateSource;
  rowNumber: number | null; // FILE일 때만
  ledgerDate: string; // YYYY-MM-DD
  type: UploadLedgerType | null; // FILE 상대의 유형이 비어 있으면 null
  amount: number;
  memo: string | null;
  categoryName: string | null;
}

export interface CandidateDuplicate {
  status: DuplicateStatus;
  reason: string | null; // UNCHECKED면 null
  matchCount: number; // 표시할 상대의 전체 수
  matches: DuplicateMatch[]; // 최대 3건
}

export interface Candidate {
  rowNumber: number; // 업로드 안에서 후보를 구별하는 번호
  type: UploadLedgerType | null;
  ledgerDate: string | null; // YYYY-MM-DD
  amount: number | null;
  categoryId: number | null;
  categoryRecommended: boolean;
  memo: string | null;
  paymentMethod: string | null;
  errors: CandidateError[];
  duplicate: CandidateDuplicate | null;
}

/** `UploadDetailResponse`: 후보 조회 응답. */
export interface UploadDetail {
  upload: Upload;
  candidates: Candidate[];
}

export interface UploadSaveItem {
  type: UploadLedgerType;
  categoryId: number;
  amount: number;
  ledgerDate: string; // YYYY-MM-DD
  memo: string | null;
  paymentMethod: string | null;
}

export interface UploadSaveRequest {
  items: UploadSaveItem[];
}

export interface UploadSaveResponse {
  savedCount: number;
}

/**
 * 저장 실패의 `details[].field`. `items[3].amount`의 번호는 보낸 배열의 위치(0부터)이며
 * `rowNumber`가 아니다. `ledgerDateInRange`는 거래일 오류다.
 */
export type UploadSaveErrorField =
  | 'items'
  | `items[${number}].${keyof UploadSaveItem | 'ledgerDateInRange'}`;

/** 업로드 API의 오류 `code` 중 화면이 구별해 쓸 수 있는 값. */
export type UploadErrorCode =
  | 'FILE_TOO_LARGE'
  | 'UPLOAD_FILE_TYPE_UNSUPPORTED'
  | 'UPLOAD_FILE_UNREADABLE'
  | 'UPLOAD_IMAGE_RESOLUTION_EXCEEDED'
  | 'UPLOAD_ROW_LIMIT_EXCEEDED'
  | 'UPLOAD_COLUMN_LIMIT_EXCEEDED'
  | 'UPLOAD_TEXT_LIMIT_EXCEEDED'
  | 'UPLOAD_NO_ROWS'
  | 'UPLOAD_IN_PROGRESS'
  | 'UPLOAD_REVIEW_LIMIT_EXCEEDED'
  | 'AI_USAGE_LIMIT_EXCEEDED'
  | 'UPLOAD_QUEUE_FULL'
  | 'UPLOAD_NOT_FOUND'
  | 'UPLOAD_NOT_READY'
  | 'UPLOAD_ALREADY_FINISHED'
  | 'CATEGORY_NOT_FOUND'
  | 'LEDGER_CATEGORY_TYPE_MISMATCH';

export type AiFeature = 'UPLOAD_SCAN' | 'REPORT' | 'CHAT';

export type AiUsagePeriod = 'DAY' | 'MONTH';

export interface AiUsage {
  feature: AiFeature;
  period: AiUsagePeriod;
  limit: number;
  used: number;
  remaining: number;
  resetAt: string; // ISO-8601 UTC
}

/** `GET /api/ai/usages`의 `data`. */
export interface AiUsageList {
  items: AiUsage[];
}

/** 브라우저 조회의 선택 설정. */
export interface UploadRequestOptions {
  signal?: AbortSignal;
  _background?: boolean; // 주기적 조회만. 전역 진행 바의 요청 수에서 뺀다
}
