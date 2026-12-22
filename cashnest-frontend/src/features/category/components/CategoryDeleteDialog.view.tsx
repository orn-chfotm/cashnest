'use client';

import { useId, type KeyboardEvent } from 'react';
import { cn } from '@/shared/lib/utils';
import { Button } from '@/shared/ui/button';
import { DialogDescription, DialogTitle } from '@/shared/ui/dialog';
import { FieldErrorView } from '@/shared/ui/FieldError.view';
import { useCategoryDelete } from '../hooks/useCategoryDelete';
import type { Category, LedgerAction } from '../types/category.types';
import { CategoryIconView } from './CategoryIcon.view';

const TABS: LedgerAction[] = ['MOVE', 'DELETE'];

interface CategoryDeleteDialogProps {
  category: Category;
  candidates: Category[]; // other categories of the same type (move targets)
  onClose: () => void;
}

// Body of the delete window. Looks up the ledger count first, then a simple confirmation (0) or the handling choice (1+).
export function CategoryDeleteDialogView({ category, candidates, onClose }: CategoryDeleteDialogProps) {
  const { count, tab, selectTab, targetId, selectTarget, confirming, onExecute, onBack, onFinalDelete, isPending, message } =
    useCategoryDelete({ categoryId: category.id, candidates, onDone: onClose });
  const baseId = useId();
  const warningHeadId = `${baseId}-warning`;

  if (count === undefined) {
    return (
      <div>
        <DialogTitle className="text-sm font-bold">카테고리 삭제</DialogTitle>
        <DialogDescription className="mt-1 text-xs text-muted-foreground">거래 건수를 확인하는 중입니다.</DialogDescription>
        <FieldErrorView message={message} />
      </div>
    );
  }

  if (count === 0) {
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
            onClick={onExecute}
          >
            삭제
          </Button>
        </div>
      </div>
    );
  }

  const tabLabel: Record<LedgerAction, string> = {
    MOVE: `거래 ${count}건을 다른 카테고리로 옮기고 삭제`,
    DELETE: `거래 ${count}건도 함께 삭제`,
  };
  const tabId = (action: LedgerAction) => `${baseId}-tab-${action}`;
  const panelId = `${baseId}-panel`;

  const onTabKeyDown = (event: KeyboardEvent<HTMLButtonElement>) => {
    if (event.key !== 'ArrowRight' && event.key !== 'ArrowLeft') {
      return;
    }
    event.preventDefault();
    const next = TABS[(TABS.indexOf(tab) + 1) % TABS.length];
    selectTab(next);
    document.getElementById(tabId(next))?.focus();
  };

  return (
    <div>
      <DialogTitle className="text-lg font-bold">카테고리 삭제</DialogTitle>
      <DialogDescription className="mt-1.5 text-sm break-words text-foreground">
        {`'${category.name}' 카테고리를 쓰는 거래가 ${count}건 있습니다.`}
      </DialogDescription>

      <div role="tablist" aria-label="거래 처리 방법" className="mt-3 grid grid-cols-2 overflow-hidden rounded-[10px] border">
        {TABS.map((action) => {
          const selected = tab === action;
          return (
            <button
              key={action}
              id={tabId(action)}
              type="button"
              role="tab"
              aria-selected={selected}
              aria-controls={panelId}
              tabIndex={selected ? 0 : -1}
              onClick={() => selectTab(action)}
              onKeyDown={onTabKeyDown}
              className={cn(
                'px-2 py-2 text-center text-xs leading-snug font-semibold break-keep',
                !selected && 'text-muted-foreground',
                selected && action === 'MOVE' && 'bg-primary text-primary-foreground',
                selected && action === 'DELETE' && 'bg-destructive text-white',
              )}
            >
              {tabLabel[action]}
            </button>
          );
        })}
      </div>

      <div id={panelId} role="tabpanel" aria-labelledby={tabId(tab)}>
        {tab === 'MOVE' && (
          <div role="radiogroup" aria-label="옮길 카테고리" className="mt-3 max-h-52 overflow-y-auto">
            {candidates.map((candidate) => (
              <label key={candidate.id} className="flex cursor-pointer items-center gap-2.5 rounded-lg px-3 py-1.5 hover:bg-muted">
                <input
                  type="radio"
                  name={`${baseId}-target`}
                  value={candidate.id}
                  checked={targetId === candidate.id}
                  onChange={() => selectTarget(candidate.id)}
                  className="size-4 accent-primary"
                />
                <CategoryIconView color={candidate.color} icon={candidate.icon} className="size-7" />
                <span className="min-w-0 flex-1 truncate text-sm">{candidate.name}</span>
              </label>
            ))}
          </div>
        )}

        {tab === 'DELETE' && confirming && (
          <div
            role="group"
            aria-labelledby={warningHeadId}
            className="mt-3.5 rounded-[10px] border border-red-200 bg-red-50 px-3.5 py-3"
          >
            <b id={warningHeadId} className="text-destructive">
              {`거래 ${count}건도 함께 삭제`}
            </b>
            <p className="mt-1.5 font-bold">{`거래 ${count}건이 영구 삭제되며 되돌릴 수 없습니다. 삭제할까요?`}</p>
          </div>
        )}

        <FieldErrorView message={message} />

        <div className="mt-3.5 flex justify-end gap-2">
          {tab === 'DELETE' && confirming ? (
            <>
              <Button type="button" variant="outline" onClick={onBack}>
                돌아가기
              </Button>
              <Button
                type="button"
                className="bg-destructive text-white hover:bg-destructive/90"
                disabled={isPending}
                onClick={onFinalDelete}
              >
                삭제
              </Button>
            </>
          ) : (
            <>
              <Button type="button" variant="outline" onClick={onClose}>
                취소
              </Button>
              <Button
                type="button"
                disabled={isPending || (tab === 'MOVE' && targetId === undefined)}
                onClick={onExecute}
                className={cn(tab === 'DELETE' && 'bg-destructive text-white hover:bg-destructive/90')}
              >
                {tab === 'MOVE' ? '옮기고 삭제' : `거래 ${count}건과 함께 삭제`}
              </Button>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
