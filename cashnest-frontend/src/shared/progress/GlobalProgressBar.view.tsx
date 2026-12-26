'use client';

import { ProgressBarView } from './ProgressBar.view';
import { useGlobalProgress } from './useGlobalProgress';

/**
 * 전역 진행 바. useGlobalProgress가 준 보임 여부를 ProgressBarView에 넘긴다.
 * 루트 레이아웃에 하나만 둔다.
 */
export function GlobalProgressBarView() {
  const visible = useGlobalProgress();
  return <ProgressBarView visible={visible} />;
}
