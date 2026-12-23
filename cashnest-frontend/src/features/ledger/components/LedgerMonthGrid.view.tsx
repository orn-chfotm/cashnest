import { cn } from '@/shared/lib/utils';
import { buildMonthGrid, getDayMarks } from '../lib/calendar';
import { describeDayMarks, formatCellAmount } from '../lib/calendarText';
import { formatKoreanDate } from '../lib/seoulDate';
import type { DailySummaryItem } from '../types/ledger.types';

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토'];

interface LedgerMonthGridProps {
  month: string; // YYYY-MM
  items: DailySummaryItem[]; // 그 달의 daily-summary 항목
  today: string; // 서버가 준 Asia/Seoul 기준 오늘(H3)
  selectedDate: string;
  onSelect: (date: string) => void;
}

// 일요일부터 시작하는 월 그리드. 날짜 칸은 640px부터 부호 있는 금액을, 그 미만은 수입·지출 점을 보여 준다(H4).
// 모든 칸은 버튼이다: 접근 가능한 이름에 날짜와 그날의 내용이 들어 있어 색만이 단서가 아니다.
export function LedgerMonthGridView({ month, items, today, selectedDate, onSelect }: LedgerMonthGridProps) {
  const { cells, weekCount } = buildMonthGrid(month);
  const [year, monthNumber] = month.split('-').map(Number);
  const weeks = Array.from({ length: weekCount }, (_, week) => cells.slice(week * 7, week * 7 + 7));

  return (
    <table className="w-full table-fixed border-separate border-spacing-0 overflow-hidden rounded-lg border-t border-l bg-card">
      <caption className="sr-only">{`${year}년 ${monthNumber}월 달력`}</caption>
      <thead>
        <tr>
          {WEEKDAYS.map((weekday) => (
            <th
              key={weekday}
              scope="col"
              className="border-r border-b bg-muted py-1 text-xs font-normal text-muted-foreground"
            >
              {weekday}
            </th>
          ))}
        </tr>
      </thead>
      <tbody>
        {weeks.map((week, weekIndex) => (
          <tr key={weekIndex}>
            {week.map((date, index) => (
              <td key={date ?? `blank-${weekIndex}-${index}`} className="h-10 border-r border-b p-0 sm:h-16">
                {date && (
                  <DayCell
                    date={date}
                    marks={getDayMarks(items, date)}
                    isToday={date === today}
                    isSelected={date === selectedDate}
                    onSelect={onSelect}
                  />
                )}
              </td>
            ))}
          </tr>
        ))}
      </tbody>
    </table>
  );
}

interface DayCellProps {
  date: string;
  marks: ReturnType<typeof getDayMarks>;
  isToday: boolean;
  isSelected: boolean;
  onSelect: (date: string) => void;
}

function DayCell({ date, marks, isToday, isSelected, onSelect }: DayCellProps) {
  const amountName = describeDayMarks(marks, 'amount');
  const dotName = describeDayMarks(marks, 'dot');

  return (
    <button
      type="button"
      aria-pressed={isSelected}
      aria-current={isToday ? 'date' : undefined}
      onClick={() => onSelect(date)}
      className={cn(
        'relative flex size-full flex-col items-center gap-0.5 px-0.5 py-0.5 text-xs outline-none hover:bg-muted focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:ring-inset sm:items-stretch sm:px-1.5 sm:py-1',
        isSelected && 'bg-secondary ring-2 ring-primary ring-inset hover:bg-secondary',
      )}
    >
      <span
        aria-hidden="true"
        className={cn(
          'inline-flex size-5 shrink-0 items-center justify-center rounded-full text-xs font-semibold sm:self-start',
          isToday && 'bg-primary text-primary-foreground',
        )}
      >
        {Number(date.slice(8))}
      </span>
      <span className="sr-only">{formatKoreanDate(date)}</span>
      {amountName && <span className="sr-only max-sm:hidden">{`, ${amountName}`}</span>}
      {dotName && <span className="sr-only sm:hidden">{`, ${dotName}`}</span>}
      <span aria-hidden="true" className="hidden flex-col items-end text-[11px] leading-tight sm:flex">
        {marks.hasIncomeDot && <span className="text-green-700">{formatCellAmount('INCOME', marks.income)}</span>}
        {marks.hasExpenseDot && <span className="text-red-700">{formatCellAmount('EXPENSE', marks.expense)}</span>}
      </span>
      <span aria-hidden="true" className="flex gap-1 sm:hidden">
        {marks.hasIncomeDot && <span data-dot="income" className="size-1.5 rounded-full bg-green-700" />}
        {marks.hasExpenseDot && <span data-dot="expense" className="size-1.5 rounded-full bg-red-700" />}
      </span>
    </button>
  );
}
