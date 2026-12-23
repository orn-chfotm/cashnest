'use client';

import { ChevronLeft, X } from 'lucide-react';
import { useEffect, useRef, useState, type KeyboardEvent } from 'react';
import { cn } from '@/shared/lib/utils';
import { Button } from '@/shared/ui/button';
import { Dialog, DialogClose, DialogContent, DialogTitle } from '@/shared/ui/dialog';
import { useCategoryPicker } from '../hooks/useCategoryPicker';
import type { Category, CategoryType } from '../types/category.types';
import { CategoryEditorView } from './CategoryEditor.view';
import { CategoryIconView } from './CategoryIcon.view';

const TYPE_LABEL: Record<CategoryType, string> = { EXPENSE: '지출', INCOME: '수입' };

interface CategoryPickerProps {
  type: CategoryType;
  selectedId: number | null;
  onSelect: (category: Category) => void; // 선택했거나 새로 등록한 카테고리
  onClose: () => void; // 선택하지 않고 폼으로 돌아간다
}

// 거래 팝업의 한 단계(자체가 dialog는 아님): 선택과 등록만 한다. 수정·삭제는 없다(구조 규칙 3).
export function CategoryPickerView({ type, selectedId, onSelect, onClose }: CategoryPickerProps) {
  const { categories, failed, reload } = useCategoryPicker(type);
  const [registering, setRegistering] = useState(false);
  const heading = useRef<HTMLHeadingElement>(null);
  const rows = useRef<(HTMLButtonElement | null)[]>([]);

  // 단계가 바뀌면 포커스를 새 단계의 제목으로 옮긴다(R30)
  useEffect(() => {
    heading.current?.focus();
  }, []);

  const list = categories ?? [];
  const tabStop = Math.max(
    list.findIndex((category) => category.id === selectedId),
    0,
  );

  // 화살표 키는 포커스만 옮긴다. 선택하면 단계를 벗어나므로 Enter/Space/클릭으로만 선택한다.
  const onRowKeyDown = (event: KeyboardEvent<HTMLButtonElement>, index: number) => {
    const move: Record<string, number> = {
      ArrowDown: index + 1,
      ArrowRight: index + 1,
      ArrowUp: index - 1,
      ArrowLeft: index - 1,
      Home: 0,
      End: list.length - 1,
    };
    if (!(event.key in move)) {
      return;
    }
    event.preventDefault();
    const target = Math.min(Math.max(move[event.key], 0), list.length - 1);
    rows.current[target]?.focus();
  };

  return (
    <div>
      <div className="mb-2 grid grid-cols-[40px_1fr_40px] items-center">
        <button
          type="button"
          aria-label="폼으로 돌아가기"
          onClick={onClose}
          className="flex size-10 items-center justify-center rounded-lg text-primary hover:bg-muted"
        >
          <ChevronLeft className="size-6" aria-hidden="true" />
        </button>
        <h2 ref={heading} tabIndex={-1} className="text-center text-base font-bold outline-none">
          카테고리 선택
        </h2>
        <span aria-hidden="true" />
      </div>

      {categories === undefined && !failed && (
        <p role="status" className="py-6 text-center text-sm text-muted-foreground">
          불러오는 중…
        </p>
      )}
      {failed && (
        <div className="py-4 text-center">
          <Button type="button" variant="outline" onClick={reload}>
            다시 불러오기
          </Button>
        </div>
      )}
      {categories && categories.length === 0 && (
        <p className="py-4 text-center text-sm text-muted-foreground">
          이 유형의 카테고리가 없습니다. 아래에서 새로 등록해주세요.
        </p>
      )}

      {list.length > 0 && (
        <div role="radiogroup" aria-label="카테고리" className="max-h-[50vh] overflow-y-auto">
          {list.map((category, index) => {
            const checked = category.id === selectedId;
            return (
              <button
                key={category.id}
                ref={(element) => {
                  rows.current[index] = element;
                }}
                type="button"
                role="radio"
                aria-checked={checked}
                tabIndex={index === tabStop ? 0 : -1}
                onClick={() => onSelect(category)}
                onKeyDown={(event) => onRowKeyDown(event, index)}
                className={cn(
                  'flex w-full items-center gap-3 rounded-lg border-b px-2 py-1.5 text-left outline-none hover:bg-muted focus-visible:ring-3 focus-visible:ring-ring/50',
                  checked && 'bg-blue-100',
                )}
              >
                <CategoryIconView color={category.color} icon={category.icon} className="size-8" />
                <span className="min-w-0 flex-1 truncate text-sm font-semibold">{category.name}</span>
                <span
                  aria-hidden="true"
                  className={cn('size-[18px] shrink-0 rounded-full border-2', checked ? 'border-[5px] border-primary' : 'border-slate-400')}
                />
              </button>
            );
          })}
        </div>
      )}

      <Button type="button" className="mt-3 w-full" onClick={() => setRegistering(true)}>
        ＋ 새 카테고리 등록
      </Button>

      {/* 거래 팝업 위의 중첩 dialog(F9): 등록만 하며, 새 카테고리는 바로 선택된다 */}
      <Dialog open={registering} onOpenChange={(open) => !open && setRegistering(false)}>
        {registering && (
          <DialogContent>
            <div className="mb-3 flex items-center justify-between">
              <DialogTitle className="text-sm font-bold">새 {TYPE_LABEL[type]} 카테고리</DialogTitle>
              <DialogClose aria-label="닫기" className="text-muted-foreground">
                <X className="size-4" aria-hidden="true" />
              </DialogClose>
            </div>
            <CategoryEditorView type={type} onClose={() => setRegistering(false)} onSaved={onSelect} />
          </DialogContent>
        )}
      </Dialog>
    </div>
  );
}
