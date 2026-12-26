'use client';

import { ChevronDownIcon, ChevronUpIcon, PlusIcon } from 'lucide-react';
import type { ReactNode } from 'react';
import { cn } from '@/shared/lib/utils';
import { Button } from '@/shared/ui/button';
import { useBottomPanel } from '../hooks/useBottomPanel';

interface LedgerBottomPanelProps {
  children: ReactNode;
  onRegister: () => void; // 떠 있는 + 버튼
}

// 홈 날짜 목록의 모바일(640px 미만) 하단 패널(H12). 접힌 상태는 268px(캘린더와 목록 머리가
// 함께 보임), 펼친 상태는 화면 높이의 80%(탭바 60px 제외). 하단 탭바(60px) 위에서 시작한다.
// 손잡이를 위아래로 끌거나 버튼을 쓴다.
// 떠 있는 + 버튼은 패널 위쪽 가장자리에 붙어 있어 패널과 함께 움직인다.
export function LedgerBottomPanelView({ children, onRegister }: LedgerBottomPanelProps) {
  const { expanded, toggle, gripProps } = useBottomPanel();
  const ToggleIcon = expanded ? ChevronDownIcon : ChevronUpIcon;

  return (
    <div
      className={cn(
        'fixed inset-x-0 bottom-[60px] z-30 flex flex-col rounded-t-2xl border-t bg-card px-4 pt-1 shadow-[0_-4px_16px_rgba(15,23,42,0.2)] transition-[height] duration-200 sm:hidden',
        expanded ? 'h-[calc(80dvh-60px)]' : 'h-[268px]',
      )}
    >
      <Button
        aria-label="거래 등록"
        size="icon-lg"
        onClick={onRegister}
        className="absolute -top-16 right-4 size-12 rounded-full shadow-lg"
      >
        <PlusIcon className="size-6" />
      </Button>
      <div className="relative flex h-8 shrink-0 items-center justify-center">
        <div
          data-testid="panel-grip"
          {...gripProps}
          className="flex h-full w-full touch-none items-center justify-center"
        >
          <span aria-hidden="true" className="h-1.5 w-10 rounded-full bg-slate-300" />
        </div>
        <Button
          variant="ghost"
          size="icon-sm"
          aria-label={expanded ? '거래 목록 접기' : '거래 목록 펼치기'}
          aria-expanded={expanded}
          onClick={toggle}
          className="absolute top-0.5 right-0"
        >
          <ToggleIcon />
        </Button>
      </div>
      {children}
    </div>
  );
}
