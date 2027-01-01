'use client';

import type { ReactNode } from 'react';
import { Button } from '@/shared/ui/button';
import { Dialog, DialogContent, DialogDescription, DialogTitle } from '@/shared/ui/dialog';

interface UploadSaveDialogProps {
  open: boolean;
  title: string;
  description: ReactNode;
  cancelLabel: string;
  confirmLabel: string;
  danger?: boolean;
  onCancel: () => void;
  onConfirm: () => void;
}

/** 저장, 버리기, 나가기 전의 확인 창. */
export function UploadSaveDialogView({
  open,
  title,
  description,
  cancelLabel,
  confirmLabel,
  danger,
  onCancel,
  onConfirm,
}: UploadSaveDialogProps) {
  return (
    <Dialog open={open} onOpenChange={(next) => !next && onCancel()}>
      {open && (
        <DialogContent variant="center" className="w-[25rem]">
          <DialogTitle className="font-bold">{title}</DialogTitle>
          <DialogDescription className="mt-2 mb-4">{description}</DialogDescription>
          <div className="flex justify-end gap-2">
            <Button type="button" variant="outline" onClick={onCancel}>
              {cancelLabel}
            </Button>
            <Button type="button" variant={danger ? 'destructive' : 'default'} onClick={onConfirm}>
              {confirmLabel}
            </Button>
          </div>
        </DialogContent>
      )}
    </Dialog>
  );
}
