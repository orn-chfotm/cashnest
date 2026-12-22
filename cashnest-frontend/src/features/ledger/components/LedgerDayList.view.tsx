import type { LedgerResponse } from '../types/ledger.types';

interface LedgerDayListProps {
  date: string;
  marks: { income: number; expense: number; count: number }; // daily-summary item of the day (H6)
  items: LedgerResponse[];
  totalElements: number;
  hasMore: boolean;
  isLoadingMore: boolean;
  variant: 'card' | 'row'; // card: desktop 3 columns, row: mobile bottom panel
  onSelect: (ledger: LedgerResponse) => void;
  onAdd: () => void;
  onLoadMore: () => void;
}

// Minimal skeleton (red step): the list is added in the green commit.
export function LedgerDayListView(_props: LedgerDayListProps) {
  return <section />;
}
