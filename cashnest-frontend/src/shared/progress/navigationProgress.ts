import { startTransition } from 'react';

/** 이동 진행 상태 연결. */

type PendingSetter = (value: boolean) => void;

let setPending: PendingSetter | null = null;

/** 루트 진행 바 컨테이너의 useOptimistic setter를 등록한다. 해제는 null. */
export function registerNavigationPending(setter: PendingSetter | null): void {
  setPending = setter;
}

/** 이동 시작을 알린다. 등록 전이면 아무것도 하지 않는다. */
export function markNavigationStart(): void {
  setPending?.(true);
}

/** onRouterTransitionStart가 없는 이동(refresh 등)을 transition 안에서 진행 표시와 함께 실행한다. */
export function startNavigation(navigate: () => void): void {
  startTransition(() => {
    markNavigationStart();
    navigate();
  });
}
