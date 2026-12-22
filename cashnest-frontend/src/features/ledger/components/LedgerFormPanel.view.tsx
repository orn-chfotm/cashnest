'use client';

import { X } from 'lucide-react';
import { useEffect, useRef, type MutableRefObject, type RefObject } from 'react';
import { CategoryPickerView } from '@/features/category/components/CategoryPicker.view';
import { cn } from '@/shared/lib/utils';
import { Button } from '@/shared/ui/button';
import { DialogClose, DialogTitle } from '@/shared/ui/dialog';
import { useLedgerPopup } from '../hooks/useLedgerPopup';
import { LEDGER_CLOSE_CONFIRM, LEDGER_DELETE_CONFIRM } from '../lib/ledgerConfirm';
import type { CategoryOption, LedgerResponse } from '../types/ledger.types';
import { LedgerFormFieldsView } from './LedgerFormFields.view';

export type CloseGuard = (reason: string) => boolean;

interface LedgerFormPanelProps {
  categories: CategoryOption[];
  ledger?: LedgerResponse;
  initialDate?: string | null;
  today: string;
  onClose: () => void;
  onSaved?: (saved: LedgerResponse) => void;
  onDeleted?: () => void;
  guardRef: MutableRefObject<CloseGuard | null>; // the dialog asks it before every close attempt
  amountRef: RefObject<HTMLInputElement | null>;
}

interface ConfirmLineProps {
  message: string;
  cancel: string;
  confirm: string;
  onCancel: () => void;
  onConfirm: () => void;
  disabled?: boolean;
}

// The footer turns into this red line instead of opening another modal (B-plan 2d)
function ConfirmLine({ message, cancel, confirm, onCancel, onConfirm, disabled }: ConfirmLineProps) {
  return (
    <div className="mt-3 flex flex-wrap items-center gap-2 rounded-xl border border-red-200 bg-red-50 px-3.5 py-2">
      <p role="alert" className="min-w-0 flex-1 text-sm font-bold text-red-700">
        {message}
      </p>
      <Button type="button" variant="outline" size="sm" autoFocus onClick={onCancel}>
        {cancel}
      </Button>
      <Button type="button" size="sm" disabled={disabled} onClick={onConfirm} className="bg-red-700 hover:bg-red-800">
        {confirm}
      </Button>
    </div>
  );
}

// Dialog body of the create/edit popup: the form step, the category step and the footer.
export function LedgerFormPanelView({
  categories,
  ledger,
  initialDate,
  today,
  onClose,
  onSaved,
  onDeleted,
  guardRef,
  amountRef,
}: LedgerFormPanelProps) {
  const popup = useLedgerPopup({ categories, ledger, initialDate, today, onClose, onSaved, onDeleted });
  const { form, confirm } = popup;
  const categoryButton = useRef<HTMLButtonElement>(null);
  const saveButton = useRef<HTMLButtonElement>(null);
  const wasInPicker = useRef(false);
  const hadConfirm = useRef(false);
  const inPicker = form.step === 'category';

  useEffect(() => {
    guardRef.current = popup.handleCloseAttempt;
    return () => {
      guardRef.current = null;
    };
  });

  // Back from the category step: focus the row that opened it (R30)
  useEffect(() => {
    if (wasInPicker.current && !inPicker) {
      categoryButton.current?.focus();
    }
    wasInPicker.current = inPicker;
  }, [inPicker]);

  // The confirm line is gone again: the focus returns to the save button
  useEffect(() => {
    if (hadConfirm.current && confirm === 'none') {
      saveButton.current?.focus();
    }
    hadConfirm.current = confirm !== 'none';
  }, [confirm]);

  return (
    <div className="relative">
      <DialogTitle className={cn('text-center text-lg font-bold', inPicker && 'sr-only')}>
        {form.isEdit ? '거래 수정' : '거래 등록'}
      </DialogTitle>
      <DialogClose
        aria-label="팝업 닫기"
        className="absolute top-0 right-0 flex size-10 items-center justify-center rounded-lg text-muted-foreground hover:bg-muted"
      >
        <X className="size-5" aria-hidden="true" />
      </DialogClose>

      {inPicker ? (
        <CategoryPickerView
          type={form.values.type}
          selectedId={form.values.categoryId === '' ? null : Number(form.values.categoryId)}
          onSelect={form.onSelectCategory}
          onClose={form.closePicker}
        />
      ) : (
        <form onSubmit={form.onSubmit} noValidate className="mt-3">
          <LedgerFormFieldsView form={form} amountRef={amountRef} categoryButtonRef={categoryButton} />

          {form.notice && (
            <p role="alert" className="mt-3 rounded-md bg-red-50 px-2.5 py-1.5 text-xs text-destructive">
              {form.notice}
            </p>
          )}

          {confirm === 'delete' && (
            <ConfirmLine
              message={LEDGER_DELETE_CONFIRM.message}
              cancel={LEDGER_DELETE_CONFIRM.cancel}
              confirm={LEDGER_DELETE_CONFIRM.confirm}
              disabled={popup.isDeleting}
              onCancel={popup.cancelConfirm}
              onConfirm={popup.onDelete}
            />
          )}
          {confirm === 'close' && (
            <ConfirmLine
              message={LEDGER_CLOSE_CONFIRM.message}
              cancel={LEDGER_CLOSE_CONFIRM.cancel}
              confirm={LEDGER_CLOSE_CONFIRM.confirm}
              onCancel={popup.cancelConfirm}
              onConfirm={onClose}
            />
          )}
          {confirm === 'none' && (
            <div className="mt-3 flex items-center gap-2">
              {form.isEdit && (
                <Button
                  type="button"
                  variant="outline"
                  onClick={popup.askDelete}
                  className="border-destructive text-destructive hover:bg-destructive/10"
                >
                  삭제
                </Button>
              )}
              <span className="flex-1" />
              <Button type="button" variant="outline" onClick={popup.requestClose}>
                취소
              </Button>
              <Button ref={saveButton} type="submit" disabled={form.isPending}>
                {form.isPending ? '저장 중' : '저장'}
              </Button>
            </div>
          )}
        </form>
      )}
    </div>
  );
}
