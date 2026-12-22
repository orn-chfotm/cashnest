'use client';

import { useRef } from 'react';
import { Dialog, DialogContent } from '@/shared/ui/dialog';
import { getSeoulToday } from '../lib/seoulDate';
import type { CategoryOption, LedgerResponse } from '../types/ledger.types';
import { LedgerFormPanelView, type CloseGuard } from './LedgerFormPanel.view';

interface LedgerFormDialogBase {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  categories: CategoryOption[]; // 페이지가 서버에서 불러온 모든 카테고리(F1)
  today?: string; // 서버가 준 Asia/Seoul 기준 오늘(H3). 기본값은 현재 시각
  onSaved?: (saved: LedgerResponse) => void; // 새로고침 뒤, 팝업이 닫히기 전: 토스트는 호출한 쪽이 정한다
  onDeleted?: () => void; // 삭제 뒤(거래가 이미 없던 경우 포함), 팝업이 닫히기 전
}

export type LedgerFormDialogProps =
  | (LedgerFormDialogBase & { mode: 'create'; initialDate?: string | null; ledger?: undefined })
  | (LedgerFormDialogBase & { mode: 'edit'; ledger: LedgerResponse; initialDate?: undefined });

// 등록·수정 팝업: 640px부터는 모달, 그 미만은 바텀 시트(공통 dialog `sheet` variant, CSS만 사용).
// 내용은 열릴 때 마운트되므로 열 때마다 새 값으로 시작한다.
export function LedgerFormDialogView({
  open,
  onOpenChange,
  categories,
  today,
  onSaved,
  onDeleted,
  ...target
}: LedgerFormDialogProps) {
  const guardRef = useRef<CloseGuard | null>(null);
  const amountRef = useRef<HTMLInputElement>(null);

  // 닫으려는 모든 시도(Esc, 닫기 버튼, 바깥 누름)는 먼저 열려 있는 패널에 묻는다: 바뀐 폼은
  // 닫기 전에 확인하고, 카테고리 단계는 닫는 대신 뒤로 가며, 확인 줄에서의 Esc는 그 줄만 닫는다.
  const handleOpenChange = (next: boolean, details: { reason: string; cancel: () => void }) => {
    if (!next && guardRef.current?.(details.reason)) {
      details.cancel();
      return;
    }
    onOpenChange(next);
  };

  return (
    <Dialog open={open} onOpenChange={handleOpenChange}>
      {open && (
        <DialogContent
          className="sm:w-[44rem]"
          initialFocus={(openType) => (openType === 'touch' ? true : amountRef.current)}
        >
          <LedgerFormPanelView
            categories={categories}
            ledger={target.ledger}
            initialDate={target.mode === 'create' ? target.initialDate : undefined}
            today={today ?? getSeoulToday()}
            onClose={() => onOpenChange(false)}
            onSaved={onSaved}
            onDeleted={onDeleted}
            guardRef={guardRef}
            amountRef={amountRef}
          />
        </DialogContent>
      )}
    </Dialog>
  );
}
