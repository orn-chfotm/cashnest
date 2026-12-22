'use client';

import { useRef } from 'react';
import { Dialog, DialogContent } from '@/shared/ui/dialog';
import { getSeoulToday } from '../lib/seoulDate';
import type { CategoryOption, LedgerResponse } from '../types/ledger.types';
import { LedgerFormPanelView, type CloseGuard } from './LedgerFormPanel.view';

interface LedgerFormDialogBase {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  categories: CategoryOption[]; // all categories the page loaded on the server (F1)
  today?: string; // Asia/Seoul today from the server (H3). Defaults to the current time
  onSaved?: (saved: LedgerResponse) => void; // after refresh, before the popup closes: the caller decides the toast
  onDeleted?: () => void; // after the delete (also when the ledger was already gone), before the popup closes
}

export type LedgerFormDialogProps =
  | (LedgerFormDialogBase & { mode: 'create'; initialDate?: string | null; ledger?: undefined })
  | (LedgerFormDialogBase & { mode: 'edit'; ledger: LedgerResponse; initialDate?: undefined });

// Create/edit popup: a modal from 640px, a bottom sheet below it (shared dialog `sheet` variant, CSS only).
// Its content mounts when it opens, so every open starts from fresh values.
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

  // Every close attempt (Esc, close button, outside press) asks the open panel first: a changed form asks
  // before closing, the category step goes back instead, and Esc on a confirm line only dismisses it.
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
