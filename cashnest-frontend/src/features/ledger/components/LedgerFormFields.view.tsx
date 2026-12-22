'use client';

import { useId, useState, type Ref } from 'react';
import { cn } from '@/shared/lib/utils';
import { FieldErrorView } from '@/shared/ui/FieldError.view';
import { Input } from '@/shared/ui/input';
import type { useLedgerForm } from '../hooks/useLedgerForm';
import { LedgerCategoryIconView } from './LedgerCategoryIcon.view';
import { LedgerTypeToggleView } from './LedgerTypeToggle.view';
import { TagChipInputView } from './TagChipInput.view';

const MEMO_MAX = 200;

interface LedgerFormFieldsProps {
  form: ReturnType<typeof useLedgerForm>;
  amountRef?: Ref<HTMLInputElement>; // the popup focuses the amount when it opens
  categoryButtonRef?: Ref<HTMLButtonElement>; // the popup focuses it again when the category step ends
}

// One form for both layouts (F10): two columns from 640px, one column below it with the extra info collapsible.
export function LedgerFormFieldsView({ form, amountRef, categoryButtonRef }: LedgerFormFieldsProps) {
  const { values, errors } = form;
  const amountId = useId();
  const dateId = useId();
  const memoId = useId();
  const memoCountId = useId();
  const paymentId = useId();
  const extraId = useId();
  const [extraOpen, setExtraOpen] = useState(false);
  const isExpense = values.type === 'EXPENSE';
  const extraHasError = Boolean(errors.memo || errors.paymentMethod || errors.tags);

  // A server error inside the collapsed area must be visible (R28): open it while rendering, so no frame hides it
  if (extraHasError && !extraOpen) {
    setExtraOpen(true);
  }

  return (
    <div className="grid gap-x-6 gap-y-3 sm:grid-cols-2">
      <div className="space-y-3">
        <p className="hidden text-xs font-bold text-muted-foreground sm:block">기본</p>
        <LedgerTypeToggleView value={values.type} onChange={form.onSelectType} />

        <div>
          <div
            className={cn(
              'rounded-xl border px-3.5 py-1.5',
              isExpense ? 'border-red-200 bg-red-50' : 'border-green-200 bg-green-50',
            )}
          >
            <label htmlFor={amountId} className="block text-xs text-muted-foreground">
              금액
            </label>
            <div className={cn('flex items-baseline gap-1', isExpense ? 'text-red-700' : 'text-green-700')}>
              <span data-testid="amount-sign" aria-hidden="true" className="text-2xl font-bold">
                {isExpense ? '-' : '+'}
              </span>
              <input
                id={amountId}
                ref={amountRef}
                name="amount"
                inputMode="numeric"
                autoComplete="off"
                placeholder="0"
                value={values.amount}
                onChange={form.onChange}
                aria-invalid={errors.amount ? true : undefined}
                className="min-w-0 flex-1 bg-transparent text-right text-2xl font-bold outline-none placeholder:text-current/40"
              />
              <span className="text-sm text-muted-foreground">원</span>
            </div>
          </div>
          <FieldErrorView message={errors.amount} />
        </div>

        <div>
          <p className="mb-1 text-xs font-semibold">카테고리</p>
          <button
            ref={categoryButtonRef}
            type="button"
            onClick={form.openPicker}
            aria-invalid={errors.categoryId ? true : undefined}
            className={cn(
              'flex min-h-11 w-full items-center justify-between gap-2 rounded-lg border px-3 text-left text-sm outline-none focus-visible:ring-3 focus-visible:ring-ring/50',
              errors.categoryId ? 'border-destructive' : 'border-input',
            )}
          >
            {form.selectedCategory ? (
              <span className="flex min-w-0 items-center gap-2.5">
                <LedgerCategoryIconView
                  color={form.selectedCategory.color}
                  icon={form.selectedCategory.icon}
                  className="size-8"
                />
                <b className="truncate">{form.selectedCategory.name}</b>
              </span>
            ) : (
              <span className="text-muted-foreground">
                {form.showEmptyCategoryGuide ? '카테고리를 등록해주세요' : '카테고리를 선택해주세요'}
              </span>
            )}
            <span className="shrink-0 text-xs text-muted-foreground">변경 ›</span>
          </button>
          {form.showEmptyCategoryGuide && (
            <p className="mt-1 rounded-md bg-blue-50 px-2.5 py-1.5 text-xs text-muted-foreground">
              이 유형의 카테고리가 없습니다. 카테고리 선택에서 새로 등록해주세요.
            </p>
          )}
          <FieldErrorView message={errors.categoryId} />
        </div>

        <div>
          <label htmlFor={dateId} className="mb-1 block text-xs font-semibold">
            거래일
          </label>
          <div className="flex items-center gap-2">
            <Input
              id={dateId}
              name="ledgerDate"
              type="date"
              value={values.ledgerDate}
              onChange={form.onChange}
              aria-invalid={errors.ledgerDate ? true : undefined}
              className="h-10 flex-1 text-sm"
            />
            {form.isDateFromSelection && (
              <span className="shrink-0 rounded-md bg-blue-50 px-2 py-1 text-xs font-semibold text-primary">
                선택한 날짜
              </span>
            )}
          </div>
          <FieldErrorView message={errors.ledgerDate} />
        </div>
      </div>

      <div className="space-y-3">
        <p className="hidden text-xs font-bold text-muted-foreground sm:block">추가 정보</p>
        <button
          type="button"
          aria-expanded={extraOpen}
          aria-controls={extraId}
          onClick={() => setExtraOpen((open) => !open)}
          className="flex w-full items-center justify-between rounded-lg border px-3 py-2.5 text-left text-sm sm:hidden"
        >
          <b>추가 정보</b>
          <span className="text-xs text-muted-foreground">
            메모 · 결제수단 · 태그 <span aria-hidden="true">{extraOpen ? '▴' : '▾'}</span>
          </span>
        </button>

        <div id={extraId} className={cn('space-y-3', !extraOpen && 'hidden', 'sm:block sm:space-y-3')}>
          <div>
            <label htmlFor={memoId} className="mb-1 block text-xs font-semibold">
              메모 <span className="font-normal text-muted-foreground">(선택)</span>
            </label>
            <div className="relative">
              <Input
                id={memoId}
                name="memo"
                value={values.memo}
                onChange={form.onChange}
                placeholder="메모를 입력하세요"
                autoComplete="off"
                aria-describedby={memoCountId}
                aria-invalid={errors.memo ? true : undefined}
                className="h-10 pr-14 text-sm"
              />
              <span
                id={memoCountId}
                className="pointer-events-none absolute top-1/2 right-2.5 -translate-y-1/2 text-xs text-muted-foreground"
              >
                {`${values.memo.length}/${MEMO_MAX}`}
              </span>
            </div>
            <FieldErrorView message={errors.memo} />
          </div>

          <div>
            <label htmlFor={paymentId} className="mb-1 block text-xs font-semibold">
              결제수단 <span className="font-normal text-muted-foreground">(선택, 직접 입력)</span>
            </label>
            <Input
              id={paymentId}
              name="paymentMethod"
              value={values.paymentMethod}
              onChange={form.onChange}
              placeholder="예: 카드, 현금"
              autoComplete="off"
              aria-invalid={errors.paymentMethod ? true : undefined}
              className="h-10 text-sm"
            />
            <FieldErrorView message={errors.paymentMethod} />
          </div>

          <div>
            <p className="mb-1 text-xs font-semibold">
              태그 <span className="font-normal text-muted-foreground">(선택, 최대 10개)</span>
            </p>
            <TagChipInputView
              tags={values.tags}
              onAddTag={form.onAddTag}
              onRemoveTag={form.onRemoveTag}
              error={errors.tags}
            />
          </div>
        </div>
      </div>
    </div>
  );
}
