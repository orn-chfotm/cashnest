import { describe, expect, it } from 'vitest';
import { LEDGER_CLOSE_CONFIRM, LEDGER_DELETE_CONFIRM } from './ledgerConfirm';

describe('ledger confirm messages (F4, F11, Q15)', () => {
  it('has the delete confirm literals', () => {
    expect(LEDGER_DELETE_CONFIRM).toEqual({
      message: '이 거래를 삭제할까요? 되돌릴 수 없습니다.',
      cancel: '취소',
      confirm: '삭제',
    });
  });

  it('has the close confirm literals', () => {
    expect(LEDGER_CLOSE_CONFIRM).toEqual({
      message: '입력한 내용이 사라집니다. 닫을까요?',
      cancel: '계속 입력',
      confirm: '닫기',
    });
  });
});
