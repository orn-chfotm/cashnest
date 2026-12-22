import { getCategories } from '@/features/category/api/category.server.api';
import { getLedgerCalendar, searchLedgers } from '@/features/ledger/api/ledger.server.api';
import { LedgerCalendarView } from '@/features/ledger/components/LedgerCalendar.view';
import { DAY_PAGE_SIZE, parseCalendarQuery } from '@/features/ledger/lib/calendar';
import { getSeoulToday } from '@/features/ledger/lib/seoulDate';

export default async function CalendarPage({
  searchParams,
}: {
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}) {
  const now = new Date();
  const query = parseCalendarQuery(await searchParams, now); // month and selected date, never invalid (H2)
  const [calendar, categories, ledgers] = await Promise.all([
    getLedgerCalendar(query),
    getCategories(), // features/category: the popup needs all categories (F1)
    searchLedgers({ from: query.date, to: query.date, size: DAY_PAGE_SIZE, page: 0 }),
  ]);

  // 4xx shows the message on the screen, 5xx is thrown by serverGet to error.tsx (H9)
  if (!calendar.ok) {
    return <p role="alert" className="p-4">{calendar.error.message}</p>;
  }
  if (!categories.ok) {
    return <p role="alert" className="p-4">{categories.error.message}</p>;
  }
  if (!ledgers.ok) {
    return <p role="alert" className="p-4">{ledgers.error.message}</p>;
  }

  return (
    <LedgerCalendarView
      query={query}
      today={getSeoulToday(now)}
      calendar={calendar.data}
      categories={categories.data}
      ledgers={ledgers.data}
    />
  );
}
