import type { PageResult } from '@/shared/api/types';
import { groupLedgersByDate } from '../lib/ledgerSearch';
import type { LedgerResponse, LedgerSearch } from '../types/ledger.types';
import { LedgerItemView } from './LedgerItem.view';
import { LedgerPaginationView } from './LedgerPagination.view';

interface LedgerSearchResultProps {
  condition: LedgerSearch;
  result: PageResult<LedgerResponse>;
  onSelect: (ledger: LedgerResponse) => void;
}

// Total, date groups of the current page (V6) and page numbers
export function LedgerSearchResultView({ condition, result, onSelect }: LedgerSearchResultProps) {
  const groups = groupLedgersByDate(result.items);

  return (
    <div>
      <p className="mb-1 text-xs text-muted-foreground">총 {result.totalElements}건 · 항목을 누르면 수정 팝업</p>
      {result.totalElements === 0 ? (
        <p className="rounded-xl border bg-card px-4 py-10 text-center text-sm text-muted-foreground">
          조건에 맞는 거래가 없습니다. 조건을 바꿔 다시 검색해보세요.
        </p>
      ) : (
        <div className="rounded-xl border bg-card px-3 py-1">
          {groups.map((group) => (
            <section key={group.date}>
              <h3 className="mt-2 mb-0.5 text-xs font-bold text-muted-foreground">{group.heading}</h3>
              <ul className="divide-y">
                {group.items.map((ledger) => (
                  <li key={ledger.id}>
                    <LedgerItemView ledger={ledger} variant="row" onSelect={onSelect} />
                  </li>
                ))}
              </ul>
            </section>
          ))}
        </div>
      )}
      <LedgerPaginationView condition={condition} totalPages={result.totalPages} />
    </div>
  );
}
