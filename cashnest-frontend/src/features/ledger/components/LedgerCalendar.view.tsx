import type { PageResult } from '@/shared/api/types';
import type {
  CalendarQuery,
  CategoryOption,
  DailySummaryResponse,
  LedgerResponse,
} from '../types/ledger.types';

interface LedgerCalendarProps {
  query: CalendarQuery; // parsed home url: month and selected date
  today: string; // Asia/Seoul today from the server (H3)
  calendar: DailySummaryResponse; // daily-summary of the month
  categories: CategoryOption[]; // for the popup (F1)
  ledgers: PageResult<LedgerResponse>; // page 0 of the selected date (size 100)
}

// Minimal skeleton (red step): the home is added in the green commit.
export function LedgerCalendarView(_props: LedgerCalendarProps) {
  return <div />;
}
