import { getCategories } from '@/features/category/api/category.server.api';
import { getLedgerCalendar, searchLedgers } from '@/features/ledger/api/ledger.server.api';
import { LedgerCalendarView } from '@/features/ledger/components/LedgerCalendar.view';
import { DAY_PAGE_SIZE, parseCalendarQuery } from '@/features/ledger/lib/calendar';
import { getSeoulToday } from '@/features/ledger/lib/seoulDate';
import { getUploads } from '@/features/upload/api/upload.server.api';
import { countUploadsToCheck } from '@/features/upload/lib/uploadListFormat';

export default async function CalendarPage({
  searchParams,
}: {
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}) {
  const now = new Date();
  const query = parseCalendarQuery(await searchParams, now); // 월과 선택 날짜. 잘못된 값이 되지 않는다(H2)
  const [calendar, categories, ledgers, uploads] = await Promise.all([
    getLedgerCalendar(query),
    getCategories(), // features/category: 팝업은 모든 카테고리가 필요하다(F1)
    searchLedgers({ from: query.date, to: query.date, size: DAY_PAGE_SIZE, page: 0 }),
    getUploads(), // features/upload: '가져오기'의 확인할 건수. 주기적으로 묻지 않는다
  ]);

  // 4xx는 화면에 메시지를 보여주고, 5xx는 serverGet이 던져 error.tsx로 보낸다(H9)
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
      // 건수 표시는 부가 정보라 4xx면 표시만 빼고 캘린더를 보인다
      uploadCheckCount={uploads.ok ? countUploadsToCheck(uploads.data) : 0}
    />
  );
}
