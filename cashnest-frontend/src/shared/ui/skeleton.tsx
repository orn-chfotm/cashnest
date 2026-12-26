import type { ComponentProps, ReactNode } from 'react';
import { cn } from '@/shared/lib/utils';

/**
 * 스켈레톤 블록 하나(shadcn/ui skeleton 소스).
 * pulse 애니메이션과 reduced-motion 처리는 `globals.css`의 `.skeleton-block`이 맡아 모든 화면에 같이 적용된다.
 */
function Skeleton({ className, ...props }: ComponentProps<'div'>) {
  return <div data-slot="skeleton" className={cn('skeleton-block rounded-md', className)} {...props} />;
}

/**
 * 스켈레톤 영역의 바깥 틀: 접근성 표시와 지연 페이드인을 한곳에서 맡는다.
 * 보조기기에는 문구 한 번만 읽히고, 블록 영역(children)은 숨긴다.
 * `className`은 블록 영역에 적용되어 화면의 배치를 정한다.
 */
function SkeletonRegion({ className, children }: { className?: string; children: ReactNode }) {
  return (
    <div role="status" aria-busy="true" className="skeleton-region">
      <span className="sr-only">불러오는 중입니다.</span>
      <div aria-hidden="true" className={className}>
        {children}
      </div>
    </div>
  );
}

export { Skeleton, SkeletonRegion };
