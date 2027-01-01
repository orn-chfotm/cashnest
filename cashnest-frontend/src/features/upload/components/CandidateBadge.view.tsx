import type { ReactNode } from 'react';
import { cn } from '@/shared/lib/utils';

const TONE = {
  error: 'border-red-700 bg-red-50 text-red-700',
  suspected: 'border-dashed border-amber-600 bg-amber-50 text-amber-800',
  unchecked: 'border-dotted border-slate-500 bg-slate-100 text-slate-700',
  ai: 'border-blue-300 bg-blue-100 text-primary',
  missing: 'border-orange-600 bg-orange-50 text-orange-900',
};

export function CandidateBadgeView({ tone, children }: { tone: keyof typeof TONE; children: ReactNode }) {
  return (
    <span className={cn('inline-block whitespace-nowrap rounded-[5px] border px-1.5 text-[11.5px] font-bold', TONE[tone])}>
      {children}
    </span>
  );
}
