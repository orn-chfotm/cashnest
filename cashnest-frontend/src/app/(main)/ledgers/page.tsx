import { getCategories } from '@/features/category/api/category.server.api';
import { searchLedgers } from '@/features/ledger/api/ledger.server.api';
import { LedgerSearchView } from '@/features/ledger/components/LedgerSearch.view';
import { parseLedgerSearch } from '@/features/ledger/lib/ledgerSearch';

export default async function LedgersPage({
  searchParams,
}: {
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}) {
  const condition = parseLedgerSearch(await searchParams);
  const [ledgers, categories] = await Promise.all([
    searchLedgers(condition), // features/ledger
    getCategories(), // features/category: the filter and the edit popup share the list
  ]);

  if (!categories.ok) {
    return (
      <p role="alert" className="p-4 text-sm text-destructive">
        {categories.error.message}
      </p>
    );
  }
  return <LedgerSearchView condition={condition} categories={categories.data} ledgers={ledgers} />;
}
