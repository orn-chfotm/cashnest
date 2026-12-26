'use client';

import { useEffect, useOptimistic, useSyncExternalStore } from 'react';
import { registerNavigationPending } from './navigationProgress';
import { getCount, subscribe } from './requestCount';
import { useProgressVisibility } from './useProgressVisibility';

/**
 * 전역 진행 바의 보임 여부를 만든다. 이동 중 여부(useOptimistic)와 api 요청 수를 모아 반환한다.
 * 루트에서 한 번만 부른다(setter 등록이 하나뿐이다).
 */
export function useGlobalProgress(): boolean {
  const [navigating, setNavigating] = useOptimistic(false);

  useEffect(() => {
    registerNavigationPending(setNavigating);
    return () => registerNavigationPending(null);
  }, [setNavigating]);

  // 서버 값 0: 서버 렌더 첫 값은 숨김이라 하이드레이션 불일치가 없다
  const requestCount = useSyncExternalStore(subscribe, getCount, () => 0);
  return useProgressVisibility(navigating || requestCount > 0);
}
