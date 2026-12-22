'use client';

import { Check } from 'lucide-react';
import { useId, useRef } from 'react';
import { cn } from '@/shared/lib/utils';
import { Button } from '@/shared/ui/button';
import { FieldErrorView } from '@/shared/ui/FieldError.view';
import { Input } from '@/shared/ui/input';
import { useCategoryForm } from '../hooks/useCategoryForm';
import { CATEGORY_PALETTE, getIconColorOn, isSameColor } from '../lib/categoryColors';
import { CATEGORY_ICONS } from '../lib/categoryIcons';
import type { Category, CategoryIcon, CategoryType } from '../types/category.types';
import { CategoryIconView } from './CategoryIcon.view';

const DEFAULT_PREVIEW_COLOR = '#6B7280';
const NATIVE_PICKER_FALLBACK = '#000000';
const HEX_PATTERN = /^#[0-9A-Fa-f]{6}$/;

const LAST_IN_TYPE_GUIDE = '유형마다 카테고리가 하나 이상 있어야 합니다.';

interface CategoryEditorProps {
  type: CategoryType;
  category?: Category; // present = edit, absent = create
  onClose: () => void; // cancel and after a successful save
  onSaved?: (saved: Category) => void; // after a successful save, before onClose (the picker selects the new one)
  onDelete?: () => void; // edit only. Absent = no delete button
  deleteDisabled?: boolean; // the last category of its type
}

// Editor body only (no overlay), so the manage screen and the ledger topic's picker can both wrap it.
export function CategoryEditorView({ type, category, onClose, onSaved, onDelete, deleteDisabled }: CategoryEditorProps) {
  const { values, errors, onChange, onSelectColor, onSelectIcon, onSubmit, isPending } = useCategoryForm({
    type,
    category,
    onDone: (saved) => {
      onSaved?.(saved);
      onClose();
    },
  });
  const guideId = useId();
  const nameId = useId();
  const pickerRef = useRef<HTMLInputElement>(null);
  const validColor = HEX_PATTERN.test(values.color);
  const isCustom = values.color !== '' && !CATEGORY_PALETTE.some((color) => isSameColor(color.hex, values.color));

  return (
    <form onSubmit={onSubmit} noValidate className="space-y-3">
      <div className="flex justify-center">
        <CategoryIconView color={validColor ? values.color : DEFAULT_PREVIEW_COLOR} icon={values.icon || 'TAG'} className="size-9 rounded-xl" />
      </div>

      <div>
        <label htmlFor={nameId} className="mb-1 block text-xs font-semibold">
          카테고리 이름
        </label>
        <Input
          id={nameId}
          name="name"
          value={values.name}
          onChange={onChange}
          aria-invalid={errors.name ? true : undefined}
        />
        <FieldErrorView message={errors.name} />
      </div>

      <div role="group" aria-label="색상">
        <p className="mb-1 text-xs font-semibold">색상</p>
        <div className="grid grid-cols-6 gap-1.5">
          {CATEGORY_PALETTE.map((color) => {
            const selected = isSameColor(color.hex, values.color);
            return (
              <button
                key={color.name}
                type="button"
                aria-label={`색상 ${color.label}`}
                aria-pressed={selected}
                onClick={() => onSelectColor(color.hex)}
                style={{ backgroundColor: color.hex }}
                className={cn(
                  'flex h-7 w-full items-center justify-center rounded-full ring-1 ring-slate-900/20',
                  getIconColorOn(color.hex) === 'light' ? 'text-white' : 'text-slate-900',
                  selected && 'ring-2 ring-primary ring-offset-2',
                )}
              >
                {selected && <Check className="size-3.5" aria-hidden="true" />}
              </button>
            );
          })}
        </div>
        <div
          className={cn(
            'relative mt-1.5 flex items-center gap-2 rounded-lg border px-2 py-1 text-xs font-semibold',
            isCustom ? 'border-primary ring-1 ring-primary' : 'border-input',
          )}
        >
          <button
            type="button"
            aria-label="색상 직접 선택"
            aria-pressed={isCustom}
            onClick={() => pickerRef.current?.click()}
            className="absolute inset-0 rounded-lg"
          />
          <span
            aria-hidden="true"
            style={isCustom && validColor ? { backgroundColor: values.color } : undefined}
            className={cn(
              'flex size-6 shrink-0 items-center justify-center rounded-full ring-1 ring-slate-900/20',
              !(isCustom && validColor) &&
                'bg-[conic-gradient(#ef4444,#eab308,#22c55e,#0ea5e9,#a855f7,#ec4899,#ef4444)]',
              isCustom && validColor && (getIconColorOn(values.color) === 'light' ? 'text-white' : 'text-slate-900'),
            )}
          >
            {isCustom && <Check className="size-3.5" />}
          </span>
          <span aria-hidden="true">직접 선택</span>
          <input
            ref={pickerRef}
            type="color"
            tabIndex={-1}
            aria-hidden="true"
            value={validColor ? values.color.toLowerCase() : NATIVE_PICKER_FALLBACK}
            onChange={(event) => onSelectColor(event.target.value)}
            className="sr-only"
          />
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
