import { ChevronLeftIcon, ChevronRightIcon } from 'lucide-react';
import { cn } from '@/shared/lib/utils';
import { Button } from '@/shared/ui/button';
import { getAdjacentMonths } from '../lib/calendar';
import { formatMonthTotal } from '../lib/calendarText';

interface LedgerMonthHeadProps {
  month: string; // YYYY-MM
  totals: { income: number; expense: number; balance: number };
  onPrev: () => void;
  onNext: () => void;
  onToday: () => void;
}

const signColor = (amount: number) => (amount > 0 ? 'text-green-700' : amount < 0 ? 'text-red-700' : '');

// Month move, 오늘 and the month totals (H5, H11): three boxes on desktop, one line on mobile.
// The move buttons are disabled at the ends of the range (2000-01, 2099-12).
export function LedgerMonthHeadView({ month, totals, onPrev, onNext, onToday }: LedgerMonthHeadProps) {
  const { prev, next } = getAdjacentMonths(month);
  const [year, monthNumber] = month.split('-').map(Number);

  return (
    <div className="flex flex-col gap-1.5 sm:flex-row sm:items-center sm:justify-between">
      <div className="flex items-center gap-2">
        <Button variant="outline" size="icon-sm" aria-label="이전 달" disabled={prev === null} onClick={onPrev}>
          <ChevronLeftIcon />
        </Button>
        <h2 className="mx-1 text-base font-bold sm:text-xl">{`${year}년 ${monthNumber}월`}</h2>
        <Button variant="outline" size="icon-sm" aria-label="다음 달" disabled={next === null} onClick={onNext}>
          <ChevronRightIcon />
        </Button>
        <Button variant="outline" size="sm" onClick={onToday}>
          오늘
        </Button>
      </div>
      <dl className="hidden gap-2 sm:flex">
        <TotalBox label="수입" text={formatMonthTotal('income', totals.income)} color="text-green-700" />
        <TotalBox label="지출" text={formatMonthTotal('expense', totals.expense)} color="text-red-700" />
        <TotalBox label="합계" text={formatMonthTotal('balance', totals.balance)} color={signColor(totals.balance)} />
      </dl>
      <p className="flex gap-3 text-xs sm:hidden">
        <span>
          수입 <b className="text-green-700">{formatMonthTotal('income', totals.income)}</b>
        </span>
        <span>
          지출 <b className="text-red-700">{formatMonthTotal('expense', totals.expense)}</b>
        </span>
      </p>
    </div>
  );
}

function TotalBox({ label, text, color }: { label: string; text: string; color: string }) {
  return (
    <div className="min-w-36 rounded-xl border bg-card px-3.5 py-1">
      <dt className="text-xs text-muted-foreground">{label}</dt>
      <dd className={cn('text-base font-bold', color)}>{text}</dd>
    </div>
  );
}
