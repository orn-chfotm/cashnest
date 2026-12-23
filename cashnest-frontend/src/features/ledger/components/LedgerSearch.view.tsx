'use client';

import { ChevronLeft } from 'lucide-react';
import Link from 'next/link';
import { useState, type FormEvent } from 'react';
import { HttpStatus } from '@/shared/api/httpStatus';
import type { ServerResult } from '@/shared/api/server';
import type { PageResult } from '@/shared/api/types';
import { Button } from '@/shared/ui/button';
import { Dialog, DialogContent, DialogTitle } from '@/shared/ui/dialog';
import { Input } from '@/shared/ui/input';
import { useLedgerSearchFilter } from '../hooks/useLedgerSearchFilter';
import type { CategoryOption, LedgerResponse, LedgerSearch } from '../types/ledger.types';
import { LedgerFormDialogView } from './LedgerFormDialog.view';
import { KEYWORD_MAX, LedgerSearchFilterView, toFilterErrors } from './LedgerSearchFilter.view';
import { LedgerSearchResultView } from './LedgerSearchResult.view';

export interface LedgerSearchProps {
  condition: LedgerSearch;
  categories: CategoryOption[];
  ledgers: ServerResult<PageResult<LedgerResponse>>;
}

// 검색 화면 /ledgers: 필터 패널(데스크톱) 또는 메모 입력 + 필터 시트(모바일), 날짜별로 묶은 결과, 수정 팝업.
export function LedgerSearchView({ condition, categories, ledgers }: LedgerSearchProps) {
  const [editing, setEditing] = useState<LedgerResponse | null>(null);
  const [filterOpen, setFilterOpen] = useState(false);

  // 모든 항목에 필터한 태그가 있으므로 결과에서 그 이름을 알 수 있다(url에는 id만 있다)
  const tagName = ledgers.ok
    ? ledgers.data.items.flatMap((item) => item.tags).find((tag) => tag.id === condition.tagId)?.name
    : undefined;
  const filter = useLedgerSearchFilter(condition, categories, tagName);

  // 400은 필터 패널에 보여 준다(입력은 계속 수정할 수 있다). 다른 실패는 결과 영역이 맡는다
  const filterErrors = !ledgers.ok && ledgers.status === HttpStatus.BAD_REQUEST ? toFilterErrors(ledgers.error) : undefined;

  const onMobileSubmit = (event: FormEvent) => {
    event.preventDefault();
    filter.submit();
  };

  return (
    <div className="mx-auto max-w-5xl">
      <header className="flex h-12 items-center gap-1 px-2 sm:h-14 sm:px-4">
        <Link href="/calendar" aria-label="캘린더로" className="flex size-9 items-center justify-center rounded-lg text-primary hover:bg-muted">
          <ChevronLeft className="size-6" aria-hidden="true" />
        </Link>
        <h1 className="flex-1 pr-9 text-center text-base font-bold">거래 검색</h1>
      </header>

      <form onSubmit={onMobileSubmit} className="flex gap-2 border-b bg-background px-3 py-2.5 sm:hidden">
        <Input
          aria-label="메모 검색"
          placeholder="메모 검색"
          className="h-10 flex-1"
          maxLength={KEYWORD_MAX}
          value={filter.values.keyword}
          onChange={(event) => filter.setField('keyword', event.target.value)}
        />
        <Button type="button" variant="outline" className="h-10 px-3" onClick={() => setFilterOpen(true)}>
          필터
        </Button>
      </form>

      <div className="flex items-start gap-3 px-3 py-3 sm:px-4">
        <aside className="hidden w-52 shrink-0 rounded-xl border bg-card p-3 sm:block">
          <LedgerSearchFilterView filter={filter} errors={filterErrors} />
        </aside>
        <div className="min-w-0 flex-1">
          {filterErrors && (
            <p role="alert" aria-label="검색 조건 오류" className="rounded-xl border bg-card px-4 py-3 text-sm text-destructive sm:hidden">
              {[filterErrors.dates, filterErrors.keyword, ...filterErrors.general].filter(Boolean).join(' ')}
            </p>
          )}
          {ledgers.ok ? (
            <LedgerSearchResultView condition={condition} result={ledgers.data} onSelect={setEditing} />
          ) : (
            !filterErrors && (
              <p role="alert" className="rounded-xl border bg-card px-4 py-6 text-sm text-destructive">
                {ledgers.error.message}
              </p>
            )
          )}
        </div>
      </div>

      <Dialog open={filterOpen} onOpenChange={setFilterOpen}>
        <DialogContent>
          <DialogTitle className="mb-3 text-center text-lg font-bold">필터</DialogTitle>
          <LedgerSearchFilterView filter={filter} errors={filterErrors} onDone={() => setFilterOpen(false)} />
        </DialogContent>
      </Dialog>

      {editing && (
        <LedgerFormDialogView
          key={editing.id}
          open
          mode="edit"
          ledger={editing}
          categories={categories}
          onOpenChange={(open) => {
            if (!open) {
              setEditing(null);
            }
          }}
        />
      )}
    </div>
  );
}
