import {
  getCategoryExpenseChanges,
  getCategoryExpenses,
  getMonthlySummary,
  getMonthlyTrend,
} from '@/features/statistics/api/statistics.server.api';
import { StatisticsView } from '@/features/statistics/components/Statistics.view';
import { parseStatisticsQuery } from '@/features/statistics/lib/statisticsQuery';

export default async function StatisticsPage({
  searchParams,
}: {
  searchParams: Promise<Record<string, string | string[] | undefined>>;
}) {
  const query = parseStatisticsQuery(await searchParams); // 이번 달 계산은 서버에서만 한다
  const [summary, categoryExpenses, trend, changes] = await Promise.all([
    getMonthlySummary(query.month),
    getCategoryExpenses(query.month),
    getMonthlyTrend(query.month, query.months),
    getCategoryExpenseChanges(query.month),
  ]);

  // 401은 조회 함수가 redirect, 5xx는 error.tsx. 그 밖의 4xx는 message를 화면에 보인다.
  const failed = [summary, categoryExpenses, trend, changes].find((result) => !result.ok);
  if (failed && !failed.ok) {
    return (
      <p role="alert" className="p-4 text-sm text-destructive">
        {failed.error.message}
      </p>
    );
  }
  if (!summary.ok || !categoryExpenses.ok || !trend.ok || !changes.ok) {
    return null; // 위에서 걸러진 경우(타입 좁히기용)
  }

  return (
    <StatisticsView
      query={query}
      summary={summary.data}
      categoryExpenses={categoryExpenses.data}
      trend={trend.data}
      changes={changes.data}
    />
  );
}
