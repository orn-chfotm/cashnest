import { cn } from '@/shared/lib/utils';
import { Skeleton, SkeletonRegion } from '@/shared/ui/skeleton';

const TAB_LABELS = ['카테고리', '월별 추이', '전월 대비'];
const SUMMARY_LABELS = ['수입', '지출'];
const ROW_COUNT = 7; // 데스크톱 목록 행 수. 모바일(640px 미만)은 앞의 4행만 보인다.
const MOBILE_ROW_COUNT = 4;

// 요약 카드: 월 이동, 잔액, 수입·지출. 라벨은 실제 글자, 값 자리만 블록
function SummaryCardBlock() {
  return (
    <section className="rounded-xl border border-slate-200 bg-white p-3.5 sm:w-[300px] sm:flex-none sm:self-start">
      <div className="flex items-center gap-2">
        <Skeleton className="size-8 rounded-lg" />
        <Skeleton className="mx-1 h-6 w-28 sm:h-7 sm:w-36" />
        <Skeleton className="size-8 rounded-lg" />
      </div>
      <div className="mt-3 sm:mt-3.5">
        <Skeleton className="h-3 w-16" />
        <Skeleton className="mt-1 h-8 w-32 sm:h-[42px] sm:w-44" />
      </div>
      <div className="mt-3 flex justify-between sm:block">
        {SUMMARY_LABELS.map((label) => (
          <div
            key={label}
            className="flex items-center gap-1 sm:justify-between sm:border-t sm:border-slate-200 sm:py-2.5"
          >
            <span className="text-[12.5px] text-slate-600">{label}</span>
            <Skeleton className="h-4 w-16 sm:h-[18px] sm:w-24" />
          </div>
        ))}
      </div>
      <p className="mt-3 hidden border-t border-slate-200 pt-2.5 text-[12.5px] text-slate-600 sm:block">
        월·기간 선택은 탭을 바꿔도 유지됩니다
      </p>
    </section>
  );
}

// 도넛: 링만 pulse하고 가운데 라벨(총 지출)은 실제 글자로 둬 깜빡이지 않는다. 링 두께는 실제 차트(안쪽 반지름 70%)와 같다.
function DonutBlock() {
  return (
    <div className="relative size-[170px] shrink-0 sm:size-[250px]">
      <Skeleton className="absolute inset-0 rounded-full" />
      <div className="absolute inset-[15%] rounded-full bg-white" />
      <div className="absolute inset-0 flex flex-col items-center justify-center text-center">
        <span className="text-[12.5px] text-slate-600">총 지출</span>
        <Skeleton className="mt-1 h-5 w-20 sm:h-6 sm:w-24" />
      </div>
    </div>
  );
}

function CategoryRowBlock({ index }: { index: number }) {
  return (
    <li className={cn('border-b border-slate-200 py-1.5 last:border-b-0', index >= MOBILE_ROW_COUNT && 'hidden sm:block')}>
      <div className="flex items-center gap-2.5">
        <Skeleton className="size-[26px] shrink-0 rounded-full sm:size-[30px]" />
        <Skeleton className="h-4 w-24" />
        <span className="flex-1" />
        <Skeleton className="h-3 w-9" />
        <Skeleton className="h-4 w-[84px] sm:w-[92px]" />
      </div>
      <Skeleton className="mt-1 ml-9 h-1 w-[calc(100%-2.25rem)] rounded-sm sm:ml-10 sm:w-[calc(100%-2.5rem)]" />
    </li>
  );
}

/**
 * 통계(/statistics) 조회 중 화면. 왼쪽 요약 카드와 오른쪽 탭(기본 탭인 카테고리의 도넛·목록)의 자리를 잡는다.
 * 탭 이름, 수입/지출, 총 지출 라벨은 변하지 않으므로 실제 글자로 둔다. 헤더와 탭바는 레이아웃이 그린다.
 */
export function StatisticsSkeletonView() {
  return (
    <SkeletonRegion className="flex flex-col gap-3 p-3 sm:flex-row sm:gap-[18px] sm:px-6 sm:py-4">
      <SummaryCardBlock />
      <div className="min-w-0 flex-1">
        <div className="mb-2.5 flex gap-1 border-b border-slate-200 sm:mb-3.5">
          {TAB_LABELS.map((label) => (
            <span
              key={label}
              className="-mb-px flex-1 border-b-[3px] border-transparent py-[9px] text-center text-[13px] font-bold text-slate-600 sm:flex-none sm:px-[18px] sm:py-2.5 sm:text-sm"
            >
              {label}
            </span>
          ))}
        </div>
        <div className="rounded-xl border border-slate-200 bg-white p-3.5 sm:min-h-[560px] sm:px-6 sm:py-5">
          <div className="flex flex-col items-center gap-2 sm:flex-row sm:gap-[30px]">
            <DonutBlock />
            <ul className="w-full flex-1">
              {Array.from({ length: ROW_COUNT }, (_, index) => (
                <CategoryRowBlock key={index} index={index} />
              ))}
            </ul>
          </div>
        </div>
      </div>
    </SkeletonRegion>
  );
}
