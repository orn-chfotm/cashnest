'use client';

import { useEffect, useRef, useState } from 'react';
import { evaluateProgressVisibility } from './progressVisibility';

/**
 * active 값을 지연(200ms)·최소 표시 시간(500ms)을 적용한 표시 여부로 바꾼다.
 * 판정은 순수 함수에 맡기고 이 훅은 시각 기록과 타이머만 관리한다.
 */
export function useProgressVisibility(active: boolean): boolean {
  const [visible, setVisible] = useState(false);
  const visibleRef = useRef(false);
  const activeSinceRef = useRef<number | null>(null);
  const visibleSinceRef = useRef<number | null>(null);

  useEffect(() => {
    let timer: ReturnType<typeof setTimeout> | undefined;

    if (active) {
      activeSinceRef.current ??= Date.now();
    } else {
      activeSinceRef.current = null;
    }

    const evaluate = () => {
      const now = Date.now();
      const result = evaluateProgressVisibility({
        active,
        visible: visibleRef.current,
        activeSince: activeSinceRef.current,
        visibleSince: visibleSinceRef.current,
        now,
      });
      if (result.visible !== visibleRef.current) {
        visibleRef.current = result.visible;
        visibleSinceRef.current = result.visible ? now : null;
        setVisible(result.visible);
      }
      if (result.waitMs !== null) timer = setTimeout(evaluate, result.waitMs);
    };

    evaluate();
    return () => clearTimeout(timer);
  }, [active]);

  return visible;
}
