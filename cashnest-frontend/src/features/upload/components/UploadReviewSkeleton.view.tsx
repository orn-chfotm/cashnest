import { Skeleton, SkeletonRegion } from '@/shared/ui/skeleton';

export function UploadReviewSkeletonView() {
  return (
    <SkeletonRegion className="space-y-2 px-2.5 py-2.5 sm:px-6">
      <Skeleton className="h-7 w-2/3" />
      <Skeleton className="h-9 w-full" />
      {Array.from({ length: 8 }, (_, index) => (
        <Skeleton key={index} className="h-9 w-full" />
      ))}
    </SkeletonRegion>
  );
}
