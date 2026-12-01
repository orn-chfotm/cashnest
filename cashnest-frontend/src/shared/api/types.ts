export interface SuccessResponse<T> {
  data: T;
}

export interface FailResponse {
  code: string;
  message: string;
  details: { field: string; reason: string }[];
}

export interface PageResult<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
