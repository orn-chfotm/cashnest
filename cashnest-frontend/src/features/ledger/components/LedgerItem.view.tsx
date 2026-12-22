import { cn } from '@/shared/lib/utils';
import { formatSignedWon } from '../lib/ledgerFormat';
import type { LedgerResponse } from '../types/ledger.types';
import { LedgerCategoryIconView } from './LedgerCategoryIcon.view';

interface LedgerItemProps {
  ledger: LedgerResponse;
  onSelect: (ledger: LedgerResponse) => void;
  variant?: 'card' | 'row'; // card: desktop home date list, row: mobile panel and search results
}

// One ledger of the home date list and the search result. A button, so the keyboard can open the edit popup.
export function LedgerItemView({ ledger, onSelect, variant = 'card' }: LedgerItemProps) {
  const isExpense = ledger.type === 'EXPENSE';

  return (
    <button
      type="button"
      data-variant={variant}
      onClick={() => onSelect(ledger)}
      className={cn(
        'flex w-full min-w-0 items-center gap-3 text-left hover:bg-muted focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none',
        variant === 'card' ? 'rounded-xl border bg-card p-3' : 'rounded-lg px-2 py-2',
      )}
    >
      <LedgerCategoryIconView color={ledger.categoryColor} icon={ledger.categoryIcon} className="size-9" />
      <span className="flex min-w-0 flex-1 flex-col">
        <span className="truncate text-sm font-semibold">{ledger.categoryName}</span>
        {ledger.memo && <span className="truncate text-xs text-muted-foreground">{ledger.memo}</span>}
        {ledger.tags.length > 0 && (
          <span className="flex flex-wrap gap-x-1.5 text-xs text-primary">
            {ledger.tags.map((tag) => (
              <span key={tag.id}>#{tag.name}</span>
            ))}
          </span>
        )}
      </span>
      <span className={cn('shrink-0 text-sm font-bold', isExpense ? 'text-red-700' : 'text-green-700')}>
        {formatSignedWon(ledger.type, ledger.amount)}
      </span>
    </button>
  );
}
