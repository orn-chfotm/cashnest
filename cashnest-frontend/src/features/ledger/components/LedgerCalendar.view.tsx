'use client';

import { PlusIcon, SearchIcon } from 'lucide-react';
import Link from 'next/link';
import type { PageResult } from '@/shared/api/types';
import { Button, buttonVariants } from '@/shared/ui/button';
import { useDayLedgers } from '../hooks/useDayLedgers';
import { useLedgerCalendar } from '../hooks/useLedgerCalendar';
import { getDayMarks, getMonthTotals } from '../lib/calendar';
import type {
  CalendarQuery,
  CategoryOption,
  DailySummaryResponse,
  LedgerResponse,
} from '../types/ledger.types';
import { LedgerBottomPanelView } from './LedgerBottomPanel.view';
import { LedgerDayListView } from './LedgerDayList.view';
import { LedgerFormDialogView } from './LedgerFormDialog.view';
import { LedgerMonthGridView } from './LedgerMonthGrid.view';
import { LedgerMonthHeadView } from './LedgerMonthHead.view';
import { SavedToastView } from './SavedToast.view';

interface LedgerCalendarProps {
  query: CalendarQuery; // parsed home url: month and selected date
  today: string; // Asia/Seoul today from the server (H3)
  calendar: DailySummaryResponse; // daily-summary of the month
  categories: CategoryOption[]; // for the popup (F1)
  ledgers: PageResult<LedgerResponse>; // page 0 of the selected date (size 100)
}

// Home calendar (H1~H13): month head, month grid, the selected day's list (cards on desktop, bottom panel on mobile),
// the create/edit popup and the saved-location toast. Both day lists share one data source (useDayLedgers).
export function LedgerCalendarView({ query, today, calendar, categories, ledgers }: LedgerCalendarProps) {
  const home = useLedgerCalendar({ query, today });
  const day = useDayLedgers({ date: query.date, resetKey: home.listVersion, first: ledgers });
  const marks = getDayMarks(calendar.items, query.date);
  const { target } = home.popup;

  const dayList = (variant: 'card' | 'row') => (
    <LedgerDayListView
      date={query.date}
      marks={marks}
      items={day.items}
      totalElements={day.totalElements}
      hasMore={day.hasMore}
      isLoadingMore={day.isPending}
      variant={variant}
      onSelect={home.openEdit}
      onAdd={home.openCreate}
      onLoadMore={day.loadMore}
    />
  );

  const dialogBase = {
    open: home.popup.open,
    onOpenChange: home.setPopupOpen,
    categories,
    today,
    onSaved: home.onSaved,
    onDeleted: home.onDeleted,
  };

  return (
    <div className="pb-72 sm:pb-8">
      <div className="relative flex h-12 items-center justify-center border-b bg-background px-3">
        <h1 className="text-base font-bold">캘린더</h1>
        <div className="absolute right-3 flex items-center gap-2">
          <Link
            href="/ledgers"
            aria-label="검색"
            className={buttonVariants({ variant: 'outline', size: 'sm' })}
          >
            <SearchIcon />
            <span className="hidden sm:inline">검색</span>
          </Link>
          <Button size="sm" className="hidden sm:inline-flex" onClick={home.openCreate}>
            <PlusIcon />
            거래 등록
          </Button>
        </div>
      </div>
      <div className="mx-auto flex max-w-6xl flex-col gap-3 px-3 py-3 sm:px-6 sm:py-4">
        <LedgerMonthHeadView
          month={query.month}
          totals={getMonthTotals(calendar)}
          onPrev={() => home.goToMonth(-1)}
          onNext={() => home.goToMonth(1)}
          onToday={home.goToToday}
        />
        <LedgerMonthGridView
          month={query.month}
          items={calendar.items}
          today={today}
          selectedDate={query.date}
          onSelect={home.selectDate}
        />
        <p className="flex justify-center gap-4 text-xs text-muted-foreground sm:hidden">
          <span className="flex items-center gap-1">
            <span aria-hidden="true" className="size-1.5 rounded-full bg-green-700" />
            수입
          </span>
          <span className="flex items-center gap-1">
            <span aria-hidden="true" className="size-1.5 rounded-full bg-red-700" />
            지출
          </span>
        </p>
        <div className="hidden sm:block">{dayList('card')}</div>
      </div>
      <LedgerBottomPanelView onRegister={home.openCreate}>{dayList('row')}</LedgerBottomPanelView>
      <SavedToastView toast={home.toast} onClose={home.closeToast} />
      {target.mode === 'create' ? (
        <LedgerFormDialogView key="create" {...dialogBase} mode="create" initialDate={query.date} />
      ) : (
        <LedgerFormDialogView key={`edit-${target.ledger.id}`} {...dialogBase} mode="edit" ledger={target.ledger} />
      )}
    </div>
  );
}
