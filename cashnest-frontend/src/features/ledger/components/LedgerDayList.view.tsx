import { PlusIcon } from 'lucide-react';
import { Button } from '@/shared/ui/button';
import { cn } from '@/shared/lib/utils';
import { formatSummaryLine } from '../lib/calendarText';
import { formatDateHeading } from '../lib/seoulDate';
import type { LedgerResponse } from '../types/ledger.types';
import { LedgerItemView } from './LedgerItem.view';

interface LedgerDayListProps {
  date: string;
  marks: { income: number; expense: number; count: number }; // 그날의 daily-summary 항목(H6)
  items: LedgerResponse[];
  totalElements: number;
  hasMore: boolean;
  isLoadingMore: boolean;
  variant: 'card' | 'row'; // card: 데스크톱 카드, row: 모바일 하단 패널
  onSelect: (ledger: LedgerResponse) => void;
  onAdd: () => void;
  onLoadMore: () => void;
}

// 홈에서 선택한 날: 제목, 요약 줄, 거래 목록, 추가 버튼, 더 보기 버튼(H6).
// 요약 줄은 daily-summary 항목에서 가져오며, 나열된 거래를 합산하지 않는다.
// row variant는 모바일 패널 본문이다: 고정된 머리와 스크롤되는 목록.
export function LedgerDayListView({
  date,
  marks,
  items,
  totalElements,
  hasMore,
  isLoadingMore,
  variant,
  onSelect,
  onAdd,
  onLoadMore,
}: LedgerDayListProps) {
  const isRow = variant === 'row';
  const summary = formatSummaryLine(marks);

  return (
    <section className={cn('flex flex-col', isRow && 'min-h-0 flex-1')}>
      <div className="flex shrink-0 items-center justify-between gap-2 py-1">
        <h2 className="text-base font-bold">{formatDateHeading(date)}</h2>
        {isRow ? (
          <Button variant="outline" size="sm" onClick={onAdd}>
            <PlusIcon />
            거래 추가
          </Button>
        ) : (
          <p className="text-sm text-muted-foreground">{summary}</p>
        )}
      </div>
      {isRow && <p className="shrink-0 pb-1 text-xs text-muted-foreground">{summary}</p>}
      <div className={cn(isRow && 'min-h-0 flex-1 overflow-y-auto pb-24')}>
        {items.length === 0 && <p className="py-3 text-sm text-muted-foreground">이 날은 거래가 없습니다.</p>}
        <ul className={cn(isRow ? 'flex flex-col' : 'grid gap-2.5 sm:grid-cols-2 lg:grid-cols-3')}>
          {items.map((item) => (
            <li key={item.id} className="min-w-0">
              <LedgerItemView ledger={item} onSelect={onSelect} variant={variant} />
            </li>
          ))}
          {!isRow && (
            <li className="min-w-0">
              <button
                type="button"
                onClick={onAdd}
                className="flex min-h-16 w-full items-center justify-center gap-1.5 rounded-xl border-2 border-dashed border-input font-semibold text-primary hover:bg-muted focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
              >
                <PlusIcon className="size-4" />
                거래 추가
              </button>
            </li>
          )}
        </ul>
        {hasMore && (
          <div className="flex flex-col items-center gap-2 py-3">
            <p className="text-xs text-muted-foreground">{`${totalElements}건 중 ${items.length}건 표시 중`}</p>
            <Button variant="outline" onClick={onLoadMore} disabled={isLoadingMore}>
              더 보기
            </Button>
          </div>
        )}
      </div>
    </section>
  );
}
