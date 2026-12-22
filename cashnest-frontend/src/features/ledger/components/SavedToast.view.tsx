'use client';

import { XIcon } from 'lucide-react';
import Link from 'next/link';
import { useEffect, useRef } from 'react';
import { Button } from '@/shared/ui/button';
import type { SavedToast } from '../lib/savedToast';

const TOAST_DURATION_MS = 5000;

interface SavedToastProps {
  toast: SavedToast | null;
  onClose: () => void;
}

// Where a ledger saved on another date went (F6, F12, Q9). The polite status region stays mounted while
// there is no toast, so the screen reader announces the message when it appears. It goes away after 5 seconds
// or with the close button. Fixed at the top centre, under the header: the bottom is taken by the mobile panel and its + button.
export function SavedToastView({ toast, onClose }: SavedToastProps) {
  const closeRef = useRef(onClose);

  useEffect(() => {
    closeRef.current = onClose;
  });

  useEffect(() => {
    if (!toast) {
      return;
    }
    const timer = setTimeout(() => closeRef.current(), TOAST_DURATION_MS);
    return () => clearTimeout(timer);
  }, [toast]);

  return (
    <div
      role="status"
      aria-live="polite"
      className="pointer-events-none fixed inset-x-0 top-14 z-40 flex justify-center px-4"
    >
      {toast && (
        <div className="pointer-events-auto flex items-center gap-3 rounded-lg bg-slate-900 py-2 pr-2 pl-4 text-sm text-white shadow-lg">
          <span>{toast.message}</span>
          <Link
            href={toast.href}
            onClick={onClose}
            className="font-bold text-blue-300 underline underline-offset-2 focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
          >
            {toast.actionLabel}
          </Link>
          <Button
            variant="ghost"
            size="icon-sm"
            aria-label="닫기"
            onClick={onClose}
            className="text-white hover:bg-white/10 hover:text-white"
          >
            <XIcon />
          </Button>
        </div>
      )}
    </div>
  );
}
