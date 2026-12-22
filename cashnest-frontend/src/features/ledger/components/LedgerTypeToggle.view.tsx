'use client';

import { useRef, type KeyboardEvent } from 'react';
import { cn } from '@/shared/lib/utils';
import type { LedgerType } from '../types/ledger.types';

interface LedgerTypeToggleProps {
  value: LedgerType;
  onChange: (type: LedgerType) => void;
}

const OPTIONS: { type: LedgerType; label: string; checkedClass: string }[] = [
  { type: 'EXPENSE', label: '지출', checkedClass: 'bg-red-700 text-white' },
  { type: 'INCOME', label: '수입', checkedClass: 'bg-green-700 text-white' },
];

// 라디오 그룹으로 동작하는 알약형 토글: 선택은 aria-checked로 나타내고, 화살표 키로 옮기며, Space/Enter로 버튼을 누른다.
export function LedgerTypeToggleView({ value, onChange }: LedgerTypeToggleProps) {
  const radios = useRef<Record<LedgerType, HTMLButtonElement | null>>({ EXPENSE: null, INCOME: null });

  // 옵션이 둘이므로 모든 화살표 키는 "다른 쪽"을 뜻한다(처음과 끝은 이어진다)
  const onKeyDown = (event: KeyboardEvent<HTMLDivElement>) => {
    if (!['ArrowLeft', 'ArrowRight', 'ArrowUp', 'ArrowDown'].includes(event.key)) {
      return;
    }
    event.preventDefault();
    const next: LedgerType = value === 'EXPENSE' ? 'INCOME' : 'EXPENSE';
    onChange(next);
    radios.current[next]?.focus();
  };

  return (
    <div
      role="radiogroup"
      aria-label="거래 유형"
      onKeyDown={onKeyDown}
      className="flex rounded-full bg-slate-100 p-0.5"
    >
      {OPTIONS.map(({ type, label, checkedClass }) => {
        const checked = value === type;
        return (
          <button
            key={type}
            ref={(element) => {
              radios.current[type] = element;
            }}
            type="button"
            role="radio"
            aria-checked={checked}
            tabIndex={checked ? 0 : -1}
            onClick={() => onChange(type)}
            className={cn(
              'flex-1 rounded-full py-1.5 text-sm font-semibold outline-none focus-visible:ring-3 focus-visible:ring-ring/50',
              checked ? checkedClass : 'text-slate-600',
            )}
          >
            {label}
          </button>
        );
      })}
    </div>
  );
}
