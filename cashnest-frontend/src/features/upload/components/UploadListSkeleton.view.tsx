import { Skeleton, SkeletonRegion } from '@/shared/ui/skeleton';

const ROW_COUNT = 4;

/** 업로드 화면(/uploads) 조회 중 화면. 올리기 카드와 목록 행의 자리를 잡는다. */
export function UploadListSkeletonView() {
  return (
    <SkeletonRegion className="pb-8">
      <div className="flex h-12 items-center justify-center border-b bg-background px-3">
        <span className="text-base font-bold">가져오기</span>
      </div>
      <div className="mx-auto flex max-w-7xl flex-col gap-4 px-3 py-3 sm:px-6 sm:py-4 xl:flex-row xl:items-start">
        <div className="rounded-xl border bg-card p-3.5 xl:w-96 xl:shrink-0">
          <Skeleton className="h-5 w-24" />
          <Skeleton className="my-2.5 h-10 w-full rounded-lg sm:h-28" />
          <Skeleton className="h-16 w-full" />
          <Skeleton className="mt-2 h-7 w-32 rounded-lg" />
        </div>
        <div className="flex min-w-0 flex-1 flex-col gap-2">
          {Array.from({ length: ROW_COUNT }, (_, index) => (
            <Skeleton key={index} className="h-28 w-full rounded-xl sm:h-12" />
          ))}
        </div>
      </div>
    </SkeletonRegion>
  );
}
