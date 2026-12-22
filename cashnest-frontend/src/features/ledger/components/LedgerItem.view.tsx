import type { LedgerResponse } from '../types/ledger.types';

interface LedgerItemProps {
  ledger: LedgerResponse;
  onSelect: (ledger: LedgerResponse) => void;
  variant?: 'card' | 'row'; // card: desktop home, row: mobile panel and search results
}

// skeleton: not implemented yet
export function LedgerItemView(props: LedgerItemProps) {
  void props;
  return null;
}
