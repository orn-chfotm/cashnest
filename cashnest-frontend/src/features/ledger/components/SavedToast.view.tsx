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

// 다른 날짜로 저장된 거래가 어디로 갔는지 알려 준다(F6, F12, Q9). polite 상태 영역은 토스트가 없는 동안에도
// 마운트되어 있어, 메시지가 나타날 때 스크린 리더가 읽어 준다. 5초 뒤 또는 닫기 버튼으로 사라진다.
// 헤더 아래 상단 중앙에 고정한다: 하단은 모바일 패널과 그 + 버튼이 차지한다.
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
