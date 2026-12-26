'use client';

import { useEffect, useOptimistic, useSyncExternalStore } from 'react';
import { registerNavigationPending } from './navigationProgress';
import { ProgressBarView } from './ProgressBar.view';
import { getCount, subscribe } from './requestCount';
import { useProgressVisibility } from './useProgressVisibility';

/**
 * 전역 진행 바 컨테이너. 이동 중 여부(useOptimistic)와 api 요청 수를 모아 view에 보임 여부를 넘긴다.
 * 루트 레이아웃에 하나만 둔다.
 */
export function ProgressBarContainer() {
  const [navigating, setNavigating] = useOptimistic(false);

  useEffect(() => {
    registerNavigationPending(setNavigating);
    return () => registerNavigationPending(null);
  }, [setNavigating]);

  // 서버 값 0: 서버 렌더 첫 값은 숨김이라 하이드레이션 불일치가 없다
  const requestCount = useSyncExternalStore(subscribe, getCount, () => 0);
  const visible = useProgressVisibility(navigating || requestCount > 0);

  return <ProgressBarView visible={visible} />;
}
