'use client';

import { ChevronDownIcon, ChevronUpIcon, PlusIcon } from 'lucide-react';
import type { ReactNode } from 'react';
import { cn } from '@/shared/lib/utils';
import { Button } from '@/shared/ui/button';
import { useBottomPanel } from '../hooks/useBottomPanel';

interface LedgerBottomPanelProps {
  children: ReactNode;
  onRegister: () => void; // the floating + button
}

// Mobile (below 640px) bottom panel of the home date list (H12). Collapsed 268px (the calendar and the list head
// are visible together), expanded 80% of the screen height. Drag the handle up or down, or use the button.
// The floating + button sits on the panel's top edge, so it moves with the panel.
export function LedgerBottomPanelView({ children, onRegister }: LedgerBottomPanelProps) {
  const { expanded, toggle, gripProps } = useBottomPanel();
  const ToggleIcon = expanded ? ChevronDownIcon : ChevronUpIcon;

  return (
    <div
      className={cn(
        'fixed inset-x-0 bottom-0 z-30 flex flex-col rounded-t-2xl border-t bg-card px-4 pt-1 shadow-[0_-4px_16px_rgba(15,23,42,0.2)] transition-[height] duration-200 sm:hidden',
        expanded ? 'h-[80dvh]' : 'h-[268px]',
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
