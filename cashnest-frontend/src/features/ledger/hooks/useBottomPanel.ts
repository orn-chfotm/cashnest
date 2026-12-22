'use client';

import { useRef, useState, type PointerEvent } from 'react';

const DRAG_THRESHOLD_PX = 40; // a shorter drag is a tap or a slip and changes nothing

// Mobile home bottom panel (H12): collapsed or expanded. The handle is dragged with pointer events (no library):
// the state follows the drag direction when the finger is released. The expand button does the same for
// the keyboard and screen readers.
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
      const dragged = startY.current - event.clientY; // positive = upward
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
