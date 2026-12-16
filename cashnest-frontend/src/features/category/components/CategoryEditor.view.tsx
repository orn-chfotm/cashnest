'use client';

import { Check } from 'lucide-react';
import { useId } from 'react';
import { cn } from '@/shared/lib/utils';
import { Button } from '@/shared/ui/button';
import { FieldErrorView } from '@/shared/ui/FieldError.view';
import { Input } from '@/shared/ui/input';
import { useCategoryForm } from '../hooks/useCategoryForm';
import { CATEGORY_COLORS } from '../lib/categoryColors';
import { CATEGORY_ICONS } from '../lib/categoryIcons';
import type { Category, CategoryColor, CategoryIcon, CategoryType } from '../types/category.types';
import { CategoryIconView } from './CategoryIcon.view';

const COLOR_LABELS: Record<CategoryColor, string> = {
  RED: '빨강',
  ORANGE: '주황',
  YELLOW: '노랑',
  LIME: '연두',
  GREEN: '초록',
  TEAL: '청록',
  SKY: '하늘',
  BLUE: '파랑',
  INDIGO: '남색',
  PURPLE: '보라',
  PINK: '분홍',
  GRAY: '회색',
};

const LAST_IN_TYPE_GUIDE = '유형마다 카테고리가 하나 이상 있어야 합니다.';

interface CategoryEditorProps {
  type: CategoryType;
  category?: Category; // present = edit, absent = create
  onClose: () => void; // cancel and after a successful save
  onDelete?: () => void; // edit only. Absent = no delete button
  deleteDisabled?: boolean; // the last category of its type
}

// Editor body only (no overlay), so the manage screen and the transaction topic's picker can both wrap it.
export function CategoryEditorView({ type, category, onClose, onDelete, deleteDisabled }: CategoryEditorProps) {
  const { values, errors, onChange, onSelectColor, onSelectIcon, onSubmit, isPending } = useCategoryForm({
    type,
    category,
    onDone: onClose,
  });
  const guideId = useId();

  return (
    <form onSubmit={onSubmit} noValidate className="space-y-3">
      <div className="flex items-start gap-3">
        <CategoryIconView color={values.color || 'GRAY'} icon={values.icon || 'TAG'} className="size-9 rounded-xl" />
        <div className="min-w-0 flex-1">
          <Input
            name="name"
            aria-label="카테고리 이름"
            placeholder="카테고리 이름"
            value={values.name}
            onChange={onChange}
            aria-invalid={errors.name ? true : undefined}
          />
          <FieldErrorView message={errors.name} />
        </div>
      </div>

      <div role="group" aria-label="색상">
        <p className="mb-1 text-xs font-semibold">색상</p>
        <div className="grid grid-cols-6 gap-1.5 sm:grid-cols-12">
          {(Object.keys(CATEGORY_COLORS) as CategoryColor[]).map((color) => {
            const selected = values.color === color;
            return (
              <button
                key={color}
                type="button"
                aria-label={`색상 ${COLOR_LABELS[color]}`}
                aria-pressed={selected}
                onClick={() => onSelectColor(color)}
                className={cn(
                  'flex size-7 items-center justify-center rounded-full ring-1 ring-slate-300',
                  CATEGORY_COLORS[color],
                  selected && 'ring-2 ring-primary',
                )}
              >
                <span className="flex size-5 items-center justify-center rounded-full bg-current">
                  {selected && <Check className="size-3 text-white" aria-hidden="true" />}
                </span>
              </button>
            );
          })}
        </div>
        <FieldErrorView message={errors.color} />
      </div>

      <div role="group" aria-label="아이콘">
        <p className="mb-1 text-xs font-semibold">아이콘</p>
        <div className="grid grid-cols-9 gap-1 sm:grid-cols-12">
          {(Object.keys(CATEGORY_ICONS) as CategoryIcon[]).map((icon) => {
            const Icon = CATEGORY_ICONS[icon];
            const selected = values.icon === icon;
            return (
              <button
                key={icon}
                type="button"
                aria-label={`아이콘 ${icon}`}
                aria-pressed={selected}
                onClick={() => onSelectIcon(icon)}
                className={cn(
                  'flex h-7 items-center justify-center rounded-md border border-transparent text-muted-foreground',
                  selected && 'border-primary bg-blue-100 text-primary',
                )}
              >
                <Icon className="size-4" aria-hidden="true" />
              </button>
            );
          })}
        </div>
        <FieldErrorView message={errors.icon} />
      </div>

      <div className="flex items-center gap-2">
        {onDelete && (
          <Button
            type="button"
            variant="outline"
            disabled={deleteDisabled}
            aria-describedby={deleteDisabled ? guideId : undefined}
            onClick={onDelete}
            className="border-destructive text-destructive hover:bg-destructive/10"
          >
            삭제
          </Button>
        )}
        <span className="flex-1" />
        <Button type="button" variant="outline" onClick={onClose}>
          취소
        </Button>
        <Button type="submit" disabled={isPending}>
          저장
        </Button>
      </div>

      {onDelete && deleteDisabled && (
        <p id={guideId} className="rounded-md bg-blue-50 px-2.5 py-1.5 text-xs text-muted-foreground">
          <b className="text-primary">ⓘ</b> {LAST_IN_TYPE_GUIDE}
        </p>
      )}
    </form>
  );
}
