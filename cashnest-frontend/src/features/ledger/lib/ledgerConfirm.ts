// Inline confirm texts that are not in the API contract (Q15). Kept in one place.
export const LEDGER_DELETE_CONFIRM = {
  message: '이 거래를 삭제할까요? 되돌릴 수 없습니다.',
  cancel: '취소',
  confirm: '삭제',
} as const;

export const LEDGER_CLOSE_CONFIRM = {
  message: '입력한 내용이 사라집니다. 닫을까요?',
  cancel: '계속 입력',
  confirm: '닫기',
} as const;
