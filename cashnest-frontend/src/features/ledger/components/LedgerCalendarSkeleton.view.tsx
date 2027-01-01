import { Skeleton, SkeletonRegion } from '@/shared/ui/skeleton';

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토'];
const WEEK_COUNT = 5; // 실제 달력은 4~6주. 가장 흔한 5주로 둔다(6주 달은 한 줄만 아래로 늘어난다).
const MONTH_TOTAL_LABELS = ['수입', '지출', '합계'];

// 거래 카드 하나(데스크톱 날짜 목록): LedgerItem의 card variant와 같은 높이
function CardBlock() {
  return (
    <div className="flex items-center gap-3 rounded-xl border bg-card p-3">
      <Skeleton className="size-9 shrink-0 rounded-full" />
      <div className="flex min-w-0 flex-1 flex-col gap-1.5">
        <Skeleton className="h-4 w-24" />
        <Skeleton className="h-3 w-16" />
      </div>
      <Skeleton className="h-4 w-16 shrink-0" />
    </div>
  );
}

// 거래 행 하나(모바일 하단 패널): LedgerItem의 row variant와 같은 높이
function RowBlock() {
  return (
    <div className="flex items-center gap-3 rounded-lg px-2 py-2">
      <Skeleton className="size-9 shrink-0 rounded-full" />
      <div className="flex min-w-0 flex-1 flex-col gap-1.5">
        <Skeleton className="h-4 w-24" />
        <Skeleton className="h-3 w-16" />
      </div>
      <Skeleton className="h-4 w-16 shrink-0" />
    </div>
  );
}

// 달력 칸 하나: 날짜 원 하나와(데스크톱) 금액 줄 하나
function DayCellBlock({ index }: { index: number }) {
  return (
    <div className="flex h-10 flex-col items-center gap-0.5 border-r border-b px-0.5 py-0.5 sm:h-16 sm:items-stretch sm:px-1.5 sm:py-1">
      <Skeleton className="size-5 shrink-0 rounded-full sm:self-start" />
      {index % 3 === 0 && <Skeleton className="hidden h-2.5 w-12 self-end sm:block" />}
    </div>
  );
}

/**
 * 캘린더(/calendar) 조회 중 화면. 실제 화면과 같은 위치·크기로 값 자리만 블록으로 둔다.
 * 화면 제목, 요일, 수입/지출/합계 라벨은 변하지 않으므로 실제 글자로 둔다.
 * 헤더와 하단 탭바는 `(main)/layout.tsx`가 그리므로 넣지 않는다.
 */
export function LedgerCalendarSkeletonView() {
  return (
    <SkeletonRegion className="pb-72 sm:pb-8">
      <div className="relative flex h-12 items-center justify-center border-b bg-background px-3">
        <span className="text-base font-bold">캘린더</span>
        <div className="absolute right-3 flex items-center gap-2">
          <Skeleton className="h-7 w-8 rounded-lg sm:w-[88px]" />
          <Skeleton className="h-7 w-8 rounded-lg sm:w-[72px]" />
          <Skeleton className="hidden h-7 w-[104px] rounded-lg sm:block" />
        </div>
      </div>

      <div className="mx-auto flex max-w-6xl flex-col gap-3 px-3 py-3 sm:px-6 sm:py-4">
        <div className="flex flex-col gap-1.5 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-center gap-2">
            <Skeleton className="size-7 rounded-lg" />
            <Skeleton className="mx-1 h-6 w-28 sm:h-7 sm:w-36" />
            <Skeleton className="size-7 rounded-lg" />
            <Skeleton className="h-7 w-12 rounded-lg" />
          </div>
          <div className="hidden gap-2 sm:flex">
            {MONTH_TOTAL_LABELS.map((label) => (
              <div key={label} className="min-w-36 rounded-xl border bg-card px-3.5 py-1">
                <span className="block text-xs text-muted-foreground">{label}</span>
                <Skeleton className="my-0.5 h-5 w-24" />
              </div>
            ))}
          </div>
          <div className="flex gap-3 text-xs sm:hidden">
            {MONTH_TOTAL_LABELS.slice(0, 2).map((label) => (
              <span key={label} className="flex h-4 items-center gap-1">
                {label}
                <Skeleton className="h-3 w-16" />
              </span>
            ))}
          </div>
        </div>

        <div className="overflow-hidden rounded-lg border-t border-l bg-card">
          <div className="grid grid-cols-7">
            {WEEKDAYS.map((weekday) => (
              <div
                key={weekday}
                className="border-r border-b bg-muted py-1 text-center text-xs text-muted-foreground"
              >
                {weekday}
              </div>
            ))}
          </div>
          <div className="grid grid-cols-7">
            {Array.from({ length: WEEK_COUNT * 7 }, (_, index) => (
              <DayCellBlock key={index} index={index} />
            ))}
          </div>
        </div>

        <p className="flex justify-center gap-4 text-xs text-muted-foreground sm:hidden">
          <span className="flex items-center gap-1">
            <span className="size-1.5 rounded-full bg-green-700" />
            수입
          </span>
          <span className="flex items-center gap-1">
            <span className="size-1.5 rounded-full bg-red-700" />
            지출
          </span>
        </p>

        <div className="hidden sm:block">
          <div className="flex items-center justify-between gap-2 py-1">
            <Skeleton className="h-6 w-44" />
            <Skeleton className="h-5 w-48" />
          </div>
          <div className="grid gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
            {Array.from({ length: 5 }, (_, index) => (
              <CardBlock key={index} />
            ))}
            <div className="min-h-16 rounded-xl border-2 border-dashed border-input" />
          </div>
        </div>
      </div>

      <div className="fixed inset-x-0 bottom-[60px] z-30 flex h-[268px] flex-col rounded-t-2xl border-t bg-card px-4 pt-1 shadow-[0_-4px_16px_rgba(15,23,42,0.2)] sm:hidden">
        <Skeleton className="absolute -top-16 right-4 size-12 rounded-full" />
        <div className="flex h-8 shrink-0 items-center justify-center">
          <span className="h-1.5 w-10 rounded-full bg-slate-300" />
        </div>
        <div className="flex shrink-0 items-center justify-between gap-2 py-1">
          <Skeleton className="h-6 w-32" />
          <Skeleton className="h-7 w-24 rounded-lg" />
        </div>
        <div className="pb-1">
          <Skeleton className="h-3 w-40" />
        </div>
        <RowBlock />
        <RowBlock />
        <RowBlock />
      </div>
    </SkeletonRegion>
  );
}
