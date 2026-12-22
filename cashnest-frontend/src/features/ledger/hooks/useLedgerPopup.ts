'use client';

import { useState } from 'react';
import type { CategoryOption, LedgerResponse } from '../types/ledger.types';
import { useLedgerDelete } from './useLedgerDelete';
import { useLedgerForm } from './useLedgerForm';

// The inline confirm line that replaces the footer: nothing, delete (F4) or close with changes (F11)
export type PopupConfirm = 'none' | 'delete' | 'close';

interface UseLedgerPopupOptions {
  categories: CategoryOption[];
  ledger?: LedgerResponse; // present = edit popup
  initialDate?: string | null; // create popup: the date the caller selected
  today: string;
  onClose: () => void; // closes the popup (the parent's onOpenChange(false))
  onSaved?: (saved: LedgerResponse) => void;
  onDeleted?: () => void;
}

// Everything behind the popup that is not layout: the form, the delete, the inline confirm lines and what
// a close attempt (Esc, the close button, 취소, an outside press) does.
export function useLedgerPopup(options: UseLedgerPopupOptions) {
  const { categories, ledger, initialDate, today, onClose, onSaved, onDeleted } = options;
  const [confirm, setConfirm] = useState<PopupConfirm>('none');

  const form = useLedgerForm({
    categories,
    ledger,
    selectedDate: initialDate,
    today,
    onSaved: (saved) => {
      onSaved?.(saved); // the caller decides the toast
      onClose();
    },
    onClose,
  });
  // A ledger that is already gone (404) also ends here: the popup closes and the list is fresh
  const remove = useLedgerDelete(ledger?.id ?? 0, () => {
    onDeleted?.();
    onClose();
  });

  // Returns true when the attempt was handled here and the popup must stay open.
  const handleCloseAttempt = (reason: string): boolean => {
    const byEscape = reason === 'escape-key';
    if (confirm === 'close') {
      if (byEscape) {
        setConfirm('none'); // Esc on the confirm line = keep editing
      }
      return true;
    }
    if (confirm === 'delete' && byEscape) {
      setConfirm('none'); // Esc on the confirm line = cancel
      return true;
    }
    if (byEscape && form.step === 'category') {
      form.closePicker(); // Esc in the category step goes back to the form
      return true;
    }
    if (form.isDirty) {
      if (form.step === 'category') {
        form.closePicker(); // the confirm line is drawn in the form step only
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
