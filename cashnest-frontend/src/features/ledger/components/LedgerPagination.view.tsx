import Link from 'next/link';
import { cn } from '@/shared/lib/utils';
import { toSearchHref } from '../lib/ledgerSearch';
import type { LedgerSearch } from '../types/ledger.types';

interface LedgerPaginationProps {
  condition: LedgerSearch; // page is the 0-based page of the url
  totalPages: number;
}

const FULL_LIST_MAX = 7;
const cellClass = 'inline-flex size-8 items-center justify-center rounded-lg border bg-background text-sm';

// 0-based page numbers to show; null = an ellipsis. Few pages: all. Many: first, last and the current with neighbours.
function pageItems(current: number, total: number): (number | null)[] {
  if (total <= FULL_LIST_MAX) {
    return Array.from({ length: total }, (_, index) => index);
  }
  const pages = [...new Set([0, current - 1, current, current + 1, total - 1])]
    .filter((value) => value >= 0 && value < total)
    .sort((a, b) => a - b);
  const items: (number | null)[] = [];
  pages.forEach((value, index) => {
    if (index > 0 && value - pages[index - 1] > 1) {
      items.push(null);
    }
    items.push(value);
  });
  return items;
}

// Page numbers (‹ 1 2 ›). Links keep the filters; the url page is 0-based, the label is 1-based.
export function LedgerPaginationView({ condition, totalPages }: LedgerPaginationProps) {
  if (totalPages <= 1) {
    return null;
  }
  const current = condition.page;
  const hrefOf = (page: number) => toSearchHref({ ...condition, page });

  return (
    <nav aria-label="페이지" className="mt-4 flex items-center justify-center gap-1.5">
      {current > 0 ? (
        <Link href={hrefOf(current - 1)} aria-label="이전 페이지" className={cellClass}>
          ‹
        </Link>
      ) : (
        <span aria-label="이전 페이지" aria-disabled="true" className={cn(cellClass, 'opacity-40')}>
          ‹
        </span>
      )}
      {pageItems(current, totalPages).map((value, index) =>
        value === null ? (
          <span key={`gap-${index}`} className="px-0.5 text-muted-foreground">
            …
          </span>
        ) : (
          <Link
            key={value}
            href={hrefOf(value)}
            aria-current={value === current ? 'page' : undefined}
            className={cn(cellClass, value === current && 'border-primary bg-primary font-bold text-primary-foreground')}
          >
            {value + 1}
          </Link>
        ),
      )}
      {current < totalPages - 1 ? (
        <Link href={hrefOf(current + 1)} aria-label="다음 페이지" className={cellClass}>
          ›
        </Link>
      ) : (
        <span aria-label="다음 페이지" aria-disabled="true" className={cn(cellClass, 'opacity-40')}>
          ›
        </span>
      )}
    </nav>
  );
}
