'use client';

import { Button } from '@/shared/ui/button';
import { DialogDescription, DialogTitle } from '@/shared/ui/dialog';
import { FieldErrorView } from '@/shared/ui/FieldError.view';
import { useCategoryDelete } from '../hooks/useCategoryDelete';
import type { Category } from '../types/category.types';

interface CategoryDeleteConfirmProps {
  category: Category;
  onClose: () => void;
}

// Body of the confirmation dialog. Temporary flow of the category topic: no transaction count or handling choice.
export function CategoryDeleteConfirmView({ category, onClose }: CategoryDeleteConfirmProps) {
  const { onConfirm, isPending, message } = useCategoryDelete(category.id, onClose);

  return (
    <div className="text-center">
      <div
        aria-hidden="true"
        className="mx-auto mb-2 flex size-10 items-center justify-center rounded-full bg-red-50 text-xl font-bold text-destructive"
      >
        !
      </div>
      <DialogTitle className="text-sm font-bold break-words">{`'${category.name}' 카테고리를 삭제할까요?`}</DialogTitle>
      <DialogDescription className="mt-1 mb-3 text-xs text-muted-foreground">
        삭제한 카테고리는 되돌릴 수 없습니다.
      </DialogDescription>
      <FieldErrorView message={message} />
      <div className="mt-3 flex gap-2">
        <Button type="button" variant="outline" className="flex-1" onClick={onClose}>
          취소
        </Button>
        <Button
          type="button"
          className="flex-1 bg-destructive text-white hover:bg-destructive/90"
          disabled={isPending}
          onClick={onConfirm}
        >
          삭제
        </Button>
      </div>
    </div>
  );
}
