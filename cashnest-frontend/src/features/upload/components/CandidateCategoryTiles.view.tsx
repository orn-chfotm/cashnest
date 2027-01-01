import type { ComponentProps, ReactNode } from 'react';
import { CategoryIconView } from '@/features/category/components/CategoryIcon.view';
import { cn } from '@/shared/lib/utils';
import type { UploadCategoryOption } from '../types/upload.types';

export type CandidateIconCode = ComponentProps<typeof CategoryIconView>['icon'];

interface CandidateCategoryTilesProps {
  label: string;
  hint?: ReactNode;
  categories: UploadCategoryOption[];
  selectedId?: string; // 없으면 선택 상태를 보이지 않는다(일괄 지정)
  onSelect: (category: UploadCategoryOption) => void;
}

/** 카테고리를 아이콘 칸으로 보이고 누르면 바로 고른다. */
export function CandidateCategoryTilesView({ label, hint, categories, selectedId, onSelect }: CandidateCategoryTilesProps) {
  return (
    <div role="group" aria-label={label}>
      <p className="mb-1.5 text-xs font-bold">
        {label} {hint}
      </p>
      {categories.length === 0 && <p className="text-xs text-muted-foreground">이 유형의 카테고리가 없습니다.</p>}
      <div className="grid grid-cols-4 gap-1.5">
        {categories.map((category) => {
          const pressed = selectedId === undefined ? undefined : selectedId === String(category.id);
          return (
            <button
              key={category.id}
              type="button"
              aria-pressed={pressed}
              onClick={() => onSelect(category)}
              className={cn(
                'flex min-w-0 flex-col items-center gap-1 rounded-[10px] border bg-background px-1 py-2 text-xs hover:bg-muted',
                pressed && 'border-2 border-primary bg-blue-50 font-bold',
              )}
            >
              <CategoryIconView color={category.color} icon={category.icon as CandidateIconCode} className="size-7" />
              <span className="max-w-full truncate">{category.name}</span>
            </button>
          );
        })}
      </div>
    </div>
  );
}
