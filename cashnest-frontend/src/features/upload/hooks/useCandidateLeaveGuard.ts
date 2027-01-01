'use client';

import { useEffect, useState } from 'react';
import { useAppRouter } from '@/shared/hooks/useAppRouter';

// 같은 앱의 다른 화면으로 가는 링크 클릭만 돌려준다
function internalTarget(event: MouseEvent): string | null {
  if (event.defaultPrevented || event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) {
    return null;
  }
  const anchor = (event.target as Element | null)?.closest?.('a[href]');
  if (!(anchor instanceof HTMLAnchorElement) || anchor.hasAttribute('download')) return null;
  if (anchor.target && anchor.target !== '_self') return null;
  const url = new URL(anchor.href, window.location.href);
  if (url.origin !== window.location.origin) return null; // 바깥 주소는 beforeunload가 맡는다
  if (url.pathname === window.location.pathname && url.search === window.location.search) return null;
  return `${url.pathname}${url.search}${url.hash}`;
}

/**
 * 고친 내용이 있을 때 떠나기 전에 확인한다. 새로고침과 창 닫기는 `beforeunload`, 화면 안의 링크는
 * 확인 창이다. 브라우저 뒤로 가기는 막지 않는다(App Router에 이동을 취소하는 API가 없다).
 */
export function useCandidateLeaveGuard(active: boolean) {
  const router = useAppRouter();
  const [target, setTarget] = useState<string | null>(null);

  useEffect(() => {
    if (!active) return;
    const onBeforeUnload = (event: BeforeUnloadEvent) => {
      event.preventDefault();
      event.returnValue = '';
    };
    // window의 capture 단계라 Next의 Link보다 먼저 실행된다
    const onClick = (event: MouseEvent) => {
      const next = internalTarget(event);
      if (!next) return;
      event.preventDefault();
      event.stopPropagation();
      setTarget(next);
    };
    window.addEventListener('beforeunload', onBeforeUnload);
    window.addEventListener('click', onClick, true);
    return () => {
      window.removeEventListener('beforeunload', onBeforeUnload);
      window.removeEventListener('click', onClick, true);
    };
  }, [active]);

  return {
    asking: target !== null,
    stay: () => setTarget(null),
    leave: () => {
      if (target) router.push(target);
      setTarget(null);
    },
  };
}
