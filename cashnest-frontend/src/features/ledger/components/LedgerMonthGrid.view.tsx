import type { DailySummaryItem } from '../types/ledger.types';

interface LedgerMonthGridProps {
  month: string; // YYYY-MM
  items: DailySummaryItem[]; // daily-summary items of the month
  today: string; // Asia/Seoul today from the server (H3)
  selectedDate: string;
  onSelect: (date: string) => void;
}

// Minimal skeleton (red step): the grid is added in the green commit.
export function LedgerMonthGridView(_props: LedgerMonthGridProps) {
  return <table />;
}
