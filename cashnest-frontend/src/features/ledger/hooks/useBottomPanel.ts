'use client';

import { useRef, useState, type PointerEvent } from 'react';

const DRAG_THRESHOLD_PX = 40; // 이보다 짧은 드래그는 탭이나 미끄러짐으로 보고 아무것도 바꾸지 않는다

// 모바일 홈 하단 패널(H12): 접힘 또는 펼침. 핸들은 pointer 이벤트로 드래그한다(라이브러리 없음):
// 손가락을 뗄 때 드래그 방향에 따라 상태가 정해진다. 펼침 버튼은 키보드와 스크린 리더 사용자를 위해
// 같은 동작을 한다.
export function useBottomPanel() {
  const [expanded, setExpanded] = useState(false);
  const startY = useRef<number | null>(null);

  const gripProps = {
    onPointerDown: (event: PointerEvent<HTMLElement>) => {
      startY.current = event.clientY;
      event.currentTarget.setPointerCapture?.(event.pointerId);
    },
    onPointerUp: (event: PointerEvent<HTMLElement>) => {
      if (startY.current === null) {
        return;
      }
      const dragged = startY.current - event.clientY; // 양수 = 위쪽
      startY.current = null;
      if (dragged >= DRAG_THRESHOLD_PX) {
        setExpanded(true);
      } else if (dragged <= -DRAG_THRESHOLD_PX) {
        setExpanded(false);
      }
    },
    onPointerCancel: () => {
      startY.current = null;
    },
  };

  return { expanded, toggle: () => setExpanded((current) => !current), gripProps };
}
