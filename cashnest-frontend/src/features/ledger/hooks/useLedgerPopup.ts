'use client';

import { useState } from 'react';
import type { CategoryOption, LedgerResponse } from '../types/ledger.types';
import { useLedgerDelete } from './useLedgerDelete';
import { useLedgerForm } from './useLedgerForm';

// 푸터를 대신하는 인라인 확인 줄: 없음, 삭제(F4), 변경 사항이 있는 채로 닫기(F11)
export type PopupConfirm = 'none' | 'delete' | 'close';

interface UseLedgerPopupOptions {
  categories: CategoryOption[];
  ledger?: LedgerResponse; // 있으면 수정 팝업
  initialDate?: string | null; // 등록 팝업: 호출하는 쪽이 선택한 날짜
  today: string;
  onClose: () => void; // 팝업을 닫는다(부모의 `onOpenChange(false)`)
  onSaved?: (saved: LedgerResponse) => void;
  onDeleted?: () => void;
}

// 레이아웃이 아닌 팝업 뒤의 모든 동작: 폼, 삭제, 인라인 확인 줄, 그리고
// 닫기 시도(Esc, 닫기 버튼, 취소, 바깥 클릭)가 하는 일.
export function useLedgerPopup(options: UseLedgerPopupOptions) {
  const { categories, ledger, initialDate, today, onClose, onSaved, onDeleted } = options;
  const [confirm, setConfirm] = useState<PopupConfirm>('none');

  const form = useLedgerForm({
    categories,
    ledger,
    selectedDate: initialDate,
    today,
    onSaved: (saved) => {
      onSaved?.(saved); // 토스트는 호출하는 쪽이 정한다
      onClose();
    },
    onClose,
  });
  // 이미 없는 거래(404)도 여기서 끝난다: 팝업이 닫히고 목록은 새 상태가 된다
  const remove = useLedgerDelete(ledger?.id ?? 0, () => {
    onDeleted?.();
    onClose();
  });

  // 시도를 여기서 처리해 팝업을 열어 두어야 하면 true를 돌려준다.
  const handleCloseAttempt = (reason: string): boolean => {
    const byEscape = reason === 'escape-key';
    if (confirm === 'close') {
      if (byEscape) {
        setConfirm('none'); // 확인 줄에서 Esc = 계속 수정
      }
      return true;
    }
    if (confirm === 'delete' && byEscape) {
      setConfirm('none'); // 확인 줄에서 Esc = 취소
      return true;
    }
    if (byEscape && form.step === 'category') {
      form.closePicker(); // 카테고리 단계에서 Esc는 폼으로 돌아간다
      return true;
    }
    if (form.isDirty) {
      if (form.step === 'category') {
        form.closePicker(); // 확인 줄은 폼 단계에서만 그린다
      }
      setConfirm('close');
      return true;
    }
    return false;
  };

  const requestClose = () => {
    if (!handleCloseAttempt('button')) {
      onClose();
    }
  };

  return {
    form,
    confirm,
    isDeleting: remove.isPending,
    handleCloseAttempt,
    requestClose,
    askDelete: () => setConfirm('delete'),
    cancelConfirm: () => setConfirm('none'),
    onDelete: remove.onDelete,
  };
}
