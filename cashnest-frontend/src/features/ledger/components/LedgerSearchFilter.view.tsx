'use client';

import { useId, type FormEvent } from 'react';
import type { FailResponse } from '@/shared/api/types';
import { cn } from '@/shared/lib/utils';
import { Button } from '@/shared/ui/button';
import { FieldErrorView } from '@/shared/ui/FieldError.view';
import { Input } from '@/shared/ui/input';
import type { LedgerSearchFilter } from '../hooks/useLedgerSearchFilter';
import type { LedgerType } from '../types/ledger.types';
import { LedgerSearchTagFilterView } from './LedgerSearchTagFilter.view';

export const KEYWORD_MAX = 50;
const TYPE_OPTIONS: { value: LedgerType | ''; label: string }[] = [
  { value: '', label: '전체' },
  { value: 'EXPENSE', label: '지출' },
  { value: 'INCOME', label: '수입' },
];

// Where the details of a 400 show in the panel (V4)
export interface FilterErrors {
  dates?: string;
  keyword?: string;
  general: string[];
}

export function toFilterErrors(error: FailResponse): FilterErrors {
  const errors: FilterErrors = { general: [] };
  error.details.forEach(({ field, reason }) => {
    if (field === 'dateRangeValid' || field === 'from' || field === 'to') {
      errors.dates ??= reason;
    } else if (field === 'keyword') {
      errors.keyword ??= reason;
    } else {
      errors.general.push(reason);
    }
  });
  if (error.details.length === 0) {
    errors.general.push(error.message);
  }
  return errors;
}

interface LedgerSearchFilterProps {
  filter: LedgerSearchFilter;
  errors?: FilterErrors;
  onDone?: () => void; // after 검색 or 초기화 (the mobile sheet closes)
}

// The filter panel: the left card on desktop, the content of the bottom sheet on mobile (V2, V6)
export function LedgerSearchFilterView({ filter, errors, onDone }: LedgerSearchFilterProps) {
  const { values, visibleCategories } = filter;
  const fromId = useId();
  const toId = useId();
  const categoryId = useId();
  const keywordId = useId();
  const typeName = useId();

  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    filter.submit();
    onDone?.();
  };

  const onReset = () => {
    filter.reset();
    onDone?.();
  };

  return (
    <form role="search" aria-label="거래 검색 조건" onSubmit={onSubmit} className="space-y-3 text-sm">
      {errors?.general.map((reason) => <FieldErrorView key={reason} message={reason} />)}

      <fieldset>
        <legend className="mb-1 text-xs font-bold text-muted-foreground">기간</legend>
        <label htmlFor={fromId} className="sr-only">
          시작일
        </label>
        <Input
          id={fromId}
          type="date"
          value={values.from}
          aria-invalid={errors?.dates ? true : undefined}
          onChange={(event) => filter.setField('from', event.target.value)}
        />
        <label htmlFor={toId} className="sr-only">
          종료일
        </label>
        <Input
          id={toId}
          type="date"
          className="mt-1"
          value={values.to}
          aria-invalid={errors?.dates ? true : undefined}
          onChange={(event) => filter.setField('to', event.target.value)}
        />
        <FieldErrorView message={errors?.dates} />
      </fieldset>

      <fieldset>
        <legend className="mb-1 text-xs font-bold text-muted-foreground">유형</legend>
        <div className="grid grid-cols-3 overflow-hidden rounded-lg border">
          {TYPE_OPTIONS.map((option) => (
            <label
              key={option.value}
              className={cn(
                'cursor-pointer py-1.5 text-center text-sm has-focus-visible:ring-3 has-focus-visible:ring-ring/50',
                values.type === option.value ? 'bg-primary font-bold text-primary-foreground' : 'text-muted-foreground',
              )}
            >
              <input
                type="radio"
                name={typeName}
                className="sr-only"
                checked={values.type === option.value}
                onChange={() => filter.selectType(option.value)}
              />
              {option.label}
            </label>
          ))}
        </div>
      </fieldset>

      <div>
        <label htmlFor={categoryId} className="mb-1 block text-xs font-bold text-muted-foreground">
          카테고리
        </label>
        <select
          id={categoryId}
          value={values.categoryId}
          onChange={(event) => filter.setField('categoryId', event.target.value)}
          className="h-9 w-full rounded-lg border border-input bg-transparent px-2 text-sm outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50"
        >
          <option value="">전체</option>
          {visibleCategories.map((category) => (
            <option key={category.id} value={category.id}>
              {category.name}
            </option>
          ))}
        </select>
      </div>

      <div>
        <p className="mb-1 text-xs font-bold text-muted-foreground">태그</p>
        <LedgerSearchTagFilterView tag={values.tag} onChange={filter.setTag} />
      </div>

      <div>
        <label htmlFor={keywordId} className="mb-1 block text-xs font-bold text-muted-foreground">
          검색어 (메모)
        </label>
        <Input
          id={keywordId}
          value={values.keyword}
          placeholder="메모에서 찾기"
          maxLength={KEYWORD_MAX}
          aria-invalid={errors?.keyword ? true : undefined}
          onChange={(event) => filter.setField('keyword', event.target.value)}
        />
        <FieldErrorView message={errors?.keyword} />
      </div>

      <div className="flex gap-1.5 pt-1">
        <Button type="button" variant="outline" className="flex-1" onClick={onReset}>
          초기화
        </Button>
        <Button type="submit" className="flex-1">
          검색
        </Button>
      </div>
    </form>
  );
}
