'use client';

import { PlusIcon, SearchIcon, UploadIcon } from 'lucide-react';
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
  query: CalendarQuery; // 파싱한 홈 url: 월과 선택한 날짜
  today: string; // 서버가 준 Asia/Seoul 기준 오늘(H3)
  calendar: DailySummaryResponse; // 그 달의 daily-summary
  categories: CategoryOption[]; // 팝업용(F1)
  ledgers: PageResult<LedgerResponse>; // 선택한 날짜의 0페이지(size 100)
  uploadCheckCount?: number; // 확인 대기와 실패 업로드를 합친 수
}

// 홈 캘린더(H1~H13): 월 머리, 월 그리드, 선택한 날의 목록(데스크톱은 카드, 모바일은 하단 패널),
// 등록·수정 팝업과 저장 위치 토스트. 두 날짜 목록은 같은 데이터 소스(useDayLedgers)를 쓴다.
export function LedgerCalendarView(props: LedgerCalendarProps) {
  const { query, today, calendar, categories, ledgers, uploadCheckCount = 0 } = props;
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
            href="/uploads"
            aria-label={uploadCheckCount > 0 ? `가져오기, 확인할 업로드 ${uploadCheckCount}건` : '가져오기'}
            className={buttonVariants({ variant: 'outline', size: 'sm' })}
          >
            <UploadIcon />
            <span className="hidden sm:inline">가져오기</span>
            {uploadCheckCount > 0 && (
              <span className="min-w-[18px] rounded-full bg-red-700 px-1 text-center text-[11px] leading-[18px] font-bold text-white">
                {uploadCheckCount}
              </span>
            )}
          </Link>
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
