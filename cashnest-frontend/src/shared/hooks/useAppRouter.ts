'use client';

import { useRouter } from 'next/navigation';
import { useMemo } from 'react';
import { startNavigation } from '@/shared/progress/navigationProgress';

/**
 * useRouter를 감싸 refresh만 진행 표시와 함께 실행한다.
 * push·replace·back 등은 그대로 넘기며, router가 같으면 같은 참조를 돌려준다.
 */
export function useAppRouter() {
  const router = useRouter();
  return useMemo(
    () => ({
      ...router,
      refresh: () => startNavigation(() => router.refresh()),
    }),
    [router],
  );
}
