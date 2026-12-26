import { Skeleton, SkeletonRegion } from '@/shared/ui/skeleton';

const GROUP_ROW_COUNTS = [3, 2]; // 날짜 묶음 두 개: 거래 3건, 2건

// 필터 항목 하나: 라벨은 실제 글자, 입력 자리는 블록
function FilterField({ label, heightClass }: { label: string; heightClass: string }) {
  return (
    <div>
      <p className="mb-1 text-xs font-bold text-muted-foreground">{label}</p>
      <Skeleton className={`${heightClass} w-full rounded-lg`} />
    </div>
  );
}

// 거래 행 하나: LedgerItem의 row variant와 같은 높이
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

/**
 * 거래 검색(/ledgers) 조회 중 화면. 필터 패널(데스크톱)·메모 입력(모바일)과 날짜별 결과 목록의 자리를 잡는다.
 * 화면 제목과 필터 라벨은 변하지 않으므로 실제 글자로 둔다. 헤더와 탭바는 레이아웃이 그린다.
 */
export function LedgerSearchSkeletonView() {
  return (
    <SkeletonRegion className="mx-auto max-w-5xl">
      <div className="flex h-12 items-center gap-1 px-2 sm:h-14 sm:px-4">
        <Skeleton className="size-9 shrink-0 rounded-lg" />
        <span className="flex-1 pr-9 text-center text-base font-bold">거래 검색</span>
      </div>

      <div className="flex gap-2 border-b bg-background px-3 py-2.5 sm:hidden">
        <Skeleton className="h-10 flex-1 rounded-lg" />
        <Skeleton className="h-10 w-14 rounded-lg" />
      </div>

      <div className="flex items-start gap-3 px-3 py-3 sm:px-4">
        <div className="hidden w-52 shrink-0 space-y-3 rounded-xl border bg-card p-3 text-sm sm:block">
          <div>
            <p className="mb-1 text-xs font-bold text-muted-foreground">기간</p>
            <Skeleton className="h-8 w-full rounded-lg" />
            <Skeleton className="mt-1 h-8 w-full rounded-lg" />
          </div>
          <FilterField label="유형" heightClass="h-[34px]" />
          <FilterField label="카테고리" heightClass="h-9" />
          <FilterField label="태그" heightClass="h-9" />
          <FilterField label="검색어 (메모)" heightClass="h-8" />
          <div className="flex gap-1.5 pt-1">
            <Skeleton className="h-8 flex-1 rounded-lg" />
            <Skeleton className="h-8 flex-1 rounded-lg" />
          </div>
        </div>

        <div className="min-w-0 flex-1">
          <div className="mb-1 flex h-4 items-center">
            <Skeleton className="h-3 w-44" />
          </div>
          <div className="rounded-xl border bg-card px-3 py-1">
            {GROUP_ROW_COUNTS.map((rowCount, groupIndex) => (
              <section key={groupIndex}>
                <div className="mt-2 mb-0.5 flex h-4 items-center">
                  <Skeleton className="h-3 w-24" />
                </div>
                <div className="divide-y">
                  {Array.from({ length: rowCount }, (_, index) => (
                    <RowBlock key={index} />
                  ))}
                </div>
              </section>
            ))}
          </div>
          <div className="mt-4 flex items-center justify-center gap-1.5">
            {Array.from({ length: 5 }, (_, index) => (
              <Skeleton key={index} className="size-8 rounded-lg" />
            ))}
          </div>
        </div>
      </div>
    </SkeletonRegion>
  );
}
