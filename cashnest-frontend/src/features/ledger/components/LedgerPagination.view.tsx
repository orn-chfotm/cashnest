import type { LedgerSearch } from '../types/ledger.types';

interface LedgerPaginationProps {
  condition: LedgerSearch; // page is the 0-based page of the url
  totalPages: number;
}

export function LedgerPaginationView(props: LedgerPaginationProps) {
  void props;
  return null;
}
