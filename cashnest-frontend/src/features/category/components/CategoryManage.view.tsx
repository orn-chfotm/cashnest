'use client';

import { Plus, X } from 'lucide-react';
import { useState } from 'react';
import Link from 'next/link';
import { Dialog, DialogClose, DialogContent, DialogTitle } from '@/shared/ui/dialog';
import type { Category, CategoryType } from '../types/category.types';
import { CategoryDeleteConfirmView } from './CategoryDeleteConfirm.view';
import { CategoryEditorView } from './CategoryEditor.view';
import { CategoryIconView } from './CategoryIcon.view';

const TYPE_LABEL: Record<CategoryType, string> = { EXPENSE: '지출', INCOME: '수입' };

type Overlay = { kind: 'create' } | { kind: 'edit' | 'delete'; category: Category } | null;

interface CategoryManageProps {
  type: CategoryType;
  categories: Category[];
}

export function CategoryManageView({ type, categories }: CategoryManageProps) {
  const [overlay, setOverlay] = useState<Overlay>(null);
  const close = () => setOverlay(null);
  const label = TYPE_LABEL[type];

  return (
    <div className="mx-auto w-full max-w-3xl px-4 py-4">
      <nav aria-label="경로" className="text-xs text-muted-foreground">
        <Link href="/settings" className="hover:underline">
          설정
        </Link>{' '}
        › <b className="text-foreground">{label} 카테고리 관리</b>
      </nav>
      <div className="mt-1 mb-3 flex items-baseline justify-between">
        <h1 className="text-xl font-bold">{label} 카테고리</h1>
        <small className="text-xs text-muted-foreground">{categories.length}개 · 타일을 눌러 수정</small>
      </div>

      <ul className="grid grid-cols-2 gap-2 sm:grid-cols-3">
        {categories.map((category) => (
          <li key={category.id}>
            <button
              type="button"
              onClick={() => setOverlay({ kind: 'edit', category })}
              className="flex h-20 w-full min-w-0 flex-col items-center justify-center gap-1 rounded-xl border bg-card px-2 text-sm hover:bg-muted"
            >
              <CategoryIconView color={category.color} icon={category.icon} className="size-8" />
              <span className="w-full truncate">{category.name}</span>
            </button>
          </li>
        ))}
        <li>
          <button
            type="button"
            onClick={() => setOverlay({ kind: 'create' })}
            className="flex h-20 w-full flex-col items-center justify-center gap-1 rounded-xl border-[1.5px] border-dashed border-slate-400 text-sm font-semibold text-primary hover:bg-muted"
          >
            <Plus className="size-5" aria-hidden="true" />
            <span>새 카테고리</span>
          </button>
        </li>
      </ul>

      <Dialog open={overlay?.kind === 'create' || overlay?.kind === 'edit'} onOpenChange={(open) => !open && close()}>
        {(overlay?.kind === 'create' || overlay?.kind === 'edit') && (
          <DialogContent>
            <div className="mb-3 flex items-center justify-between">
              <DialogTitle className="text-sm font-bold">
                {overlay.kind === 'create' ? `새 ${label} 카테고리` : `${label} 카테고리 수정`}
              </DialogTitle>
              <DialogClose aria-label="닫기" className="text-muted-foreground">
                <X className="size-4" aria-hidden="true" />
              </DialogClose>
            </div>
            {overlay.kind === 'create' ? (
              <CategoryEditorView type={type} onClose={close} />
            ) : (
              <CategoryEditorView
                type={type}
                category={overlay.category}
                onClose={close}
                deleteDisabled={categories.length <= 1}
                onDelete={() => setOverlay({ kind: 'delete', category: overlay.category })}
              />
            )}
          </DialogContent>
        )}
      </Dialog>

      <Dialog open={overlay?.kind === 'delete'} onOpenChange={(open) => !open && close()}>
        {overlay?.kind === 'delete' && (
          <DialogContent variant="center">
            <CategoryDeleteConfirmView category={overlay.category} onClose={close} />
          </DialogContent>
        )}
      </Dialog>
    </div>
  );
}
