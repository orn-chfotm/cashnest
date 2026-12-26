import { cn } from '@/shared/lib/utils';
import { Skeleton, SkeletonRegion } from '@/shared/ui/skeleton';

const TILE_COUNT = 9; // 데스크톱(3열) 3줄. 모바일(2열)은 앞의 8개만 보인다.
const MOBILE_TILE_COUNT = 8;

/**
 * 카테고리 관리(/settings/categories/income·expense) 조회 중 화면. 수입·지출이 같은 모양을 쓴다.
 * 제목은 수입/지출에 따라 달라지므로 블록이고, 변하지 않는 "설정 ›"만 실제 글자로 둔다.
 * 헤더와 탭바는 레이아웃이 그린다.
 */
export function CategoryManageSkeletonView() {
  return (
    <SkeletonRegion className="mx-auto w-full max-w-3xl pb-4">
      <div className="grid h-13 grid-cols-[44px_1fr_44px] items-center border-b bg-background px-2">
        <Skeleton className="size-10 rounded-lg" />
        <div className="flex justify-center">
          <Skeleton className="h-5 w-32" />
        </div>
        <span />
      </div>
      <div className="flex items-center gap-1 border-b bg-background px-4 py-2 text-xs text-muted-foreground">
        <span>설정 ›</span>
        <Skeleton className="h-3 w-20" />
      </div>
      <div className="mt-3 mb-2.5 flex h-4 items-center justify-center px-4">
        <Skeleton className="h-3 w-28" />
      </div>

      <div className="grid grid-cols-2 gap-2 px-4 sm:grid-cols-3">
        {Array.from({ length: TILE_COUNT }, (_, index) => (
          <div
            key={index}
            className={cn(
              'flex h-20 min-w-0 flex-col items-center justify-center gap-1 rounded-xl border bg-card px-2',
              index >= MOBILE_TILE_COUNT && 'hidden sm:flex',
            )}
          >
            <Skeleton className="size-8 rounded-full" />
            <Skeleton className="h-3.5 w-14" />
          </div>
        ))}
        <div className="h-20 rounded-xl border-[1.5px] border-dashed border-slate-400" />
      </div>
    </SkeletonRegion>
  );
}
