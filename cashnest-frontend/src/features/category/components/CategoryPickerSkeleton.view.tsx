import { Skeleton, SkeletonRegion } from '@/shared/ui/skeleton';

const ROW_COUNT = 5;

/**
 * 거래 입력 시트의 카테고리 선택, 첫 응답 전 목록 자리. 제목과 등록 버튼은 CategoryPicker가 그대로 그린다.
 * 행 높이(45px)는 실제 목록 행(아이콘 32px + 위아래 6px + 아래 선 1px)과 같다.
 */
export function CategoryPickerSkeletonView() {
  return (
    <SkeletonRegion>
      {Array.from({ length: ROW_COUNT }, (_, index) => (
        <div key={index} className="flex items-center gap-3 rounded-lg border-b px-2 py-1.5">
          <Skeleton className="size-8 shrink-0 rounded-full" />
          <Skeleton className="h-4 w-24" />
          <span className="flex-1" />
          <Skeleton className="size-[18px] shrink-0 rounded-full" />
        </div>
      ))}
    </SkeletonRegion>
  );
}
