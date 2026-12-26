import Link from 'next/link';
import { cn } from '@/shared/lib/utils';
import { toTrendBars } from '../lib/statisticsChart';
import { formatDiff } from '../lib/statisticsFormat';
import {
  getAdjacentMonths,
  getStatisticsTab,
  toStatisticsHref,
  withMonths,
  withTab,
} from '../lib/statisticsQuery';
import type {
  CategoryExpenseChangesResponse,
  CategoryExpensesResponse,
  MonthlySummaryResponse,
  MonthlyTrendResponse,
  StatisticsMonths,
  StatisticsQuery,
  StatisticsTab,
} from '../types/statistics.types';
import { CategoryPanelView } from './CategoryPanel.view';
import { ChangesPanelView } from './ChangesPanel.view';
import { TrendPanelView } from './TrendPanel.view';

interface StatisticsProps {
  query: StatisticsQuery;
  summary: MonthlySummaryResponse;
  categoryExpenses: CategoryExpensesResponse;
  trend: MonthlyTrendResponse;
  changes: CategoryExpenseChangesResponse;
}

const TABS: { tab: StatisticsTab; label: string }[] = [
  { tab: 'category', label: '카테고리' },
  { tab: 'trend', label: '월별 추이' },
  { tab: 'changes', label: '전월 대비' },
];

const MONTH_BUTTON = 'inline-flex h-8 w-8 items-center justify-center rounded-lg border border-[#8493a8] bg-white font-semibold';

// 수입은 초록, 지출·음수 잔액은 빨강, 0원은 회색
function amountColor(amount: number, positiveClass: string) {
  if (amount === 0) return 'text-slate-600';
  return positiveClass;
}

function MonthNav({ query }: { query: StatisticsQuery }) {
  const { prev, next } = getAdjacentMonths(query.month);
  const [year, month] = query.month.split('-');

  return (
    <div className="flex items-center gap-2">
      {prev ? (
        <Link href={toStatisticsHref({ ...query, month: prev })} scroll={false} aria-label="이전 달" className={MONTH_BUTTON}>
          ‹
        </Link>
      ) : (
        <button type="button" disabled aria-label="이전 달" className={cn(MONTH_BUTTON, 'opacity-40')}>
          ‹
        </button>
      )}
      <h1 className="mx-1 text-[17px] font-bold sm:text-[21px]">
        {year}년 {Number(month)}월
      </h1>
      {next ? (
        <Link href={toStatisticsHref({ ...query, month: next })} scroll={false} aria-label="다음 달" className={MONTH_BUTTON}>
          ›
        </Link>
      ) : (
        <button type="button" disabled aria-label="다음 달" className={cn(MONTH_BUTTON, 'opacity-40')}>
          ›
        </button>
      )}
    </div>
  );
}

function SummaryCard({ query, summary }: { query: StatisticsQuery; summary: MonthlySummaryResponse }) {
  const isNegative = summary.balance < 0;
  const income = amountColor(summary.income, 'text-[#15803d]');
  const expense = amountColor(summary.expense, 'text-[#b91c1c]');

  return (
    <section
      aria-label="월 요약"
      className="rounded-xl border border-slate-200 bg-white p-3.5 sm:w-[300px] sm:flex-none sm:self-start"
    >
      <MonthNav query={query} />
      <div className="mt-3 sm:mt-3.5">
        <p className="text-[12.5px] text-slate-600">{Number(query.month.slice(5, 7))}월 잔액</p>
        <strong
          className={cn(
            'block text-[26px] leading-tight sm:text-[34px]',
            isNegative ? 'text-[#b91c1c]' : amountColor(summary.balance, 'text-[#15803d]'),
          )}
        >
          {formatDiff(summary.balance)}
        </strong>
        {isNegative && <p className="text-[12.5px] font-semibold text-[#b91c1c]">지출이 수입보다 많습니다</p>}
      </div>
      <dl className="mt-3 flex justify-between sm:block">
        <div className="flex items-baseline gap-1 sm:justify-between sm:border-t sm:border-slate-200 sm:py-2.5">
          <dt className="text-[12.5px] text-slate-600">수입</dt>
          <dd className={cn('text-[13px] font-bold sm:text-[17px]', income)}>{formatDiff(summary.income)}</dd>
        </div>
        <div className="flex items-baseline gap-1 sm:justify-between sm:border-t sm:border-slate-200 sm:py-2.5">
          <dt className="text-[12.5px] text-slate-600">지출</dt>
          <dd className={cn('text-[13px] font-bold sm:text-[17px]', expense)}>{formatDiff(-summary.expense)}</dd>
        </div>
      </dl>
      <p className="mt-3 hidden border-t border-slate-200 pt-2.5 text-[12.5px] text-slate-600 sm:block">
        월·기간 선택은 탭을 바꿔도 유지됩니다
      </p>
    </section>
  );
}

function TabNav({ query }: { query: StatisticsQuery }) {
  const current = getStatisticsTab(query);

  return (
    <nav aria-label="통계 보기" className="mb-2.5 flex gap-1 border-b border-slate-200 sm:mb-3.5">
      {TABS.map(({ tab, label }) => (
        <Link
          key={tab}
          href={toStatisticsHref(withTab(query, tab))}
          scroll={false}
          aria-current={tab === current ? 'page' : undefined}
          className={cn(
            '-mb-px flex-1 border-b-[3px] py-[9px] text-center text-[13px] font-bold sm:flex-none sm:px-[18px] sm:py-2.5 sm:text-sm',
            tab === current ? 'border-primary text-primary' : 'border-transparent text-slate-600',
          )}
        >
          {label}
        </Link>
      ))}
    </nav>
  );
}

/** 통계 화면: 요약 카드 + 밑줄 탭(카테고리 | 월별 추이 | 전월 대비). 탭·월 이동은 URL 링크다. */
export function StatisticsView({ query, summary, categoryExpenses, trend, changes }: StatisticsProps) {
  const current = getStatisticsTab(query);
  const periodHrefs = Object.fromEntries(
    ([6, 12] as StatisticsMonths[]).map((months) => [months, toStatisticsHref(withMonths(query, months))]),
  ) as Record<StatisticsMonths, string>;

  return (
    <div className="flex flex-col gap-3 p-3 sm:flex-row sm:gap-[18px] sm:px-6 sm:py-4">
      <SummaryCard query={query} summary={summary} />
      <div className="min-w-0 flex-1">
        <TabNav query={query} />
        <div className="rounded-xl border border-slate-200 bg-white p-3.5 sm:min-h-[560px] sm:px-6 sm:py-5">
          {current === 'category' && <CategoryPanelView month={query.month} data={categoryExpenses} />}
          {current === 'trend' && (
            <TrendPanelView
              bars={toTrendBars(trend.items)}
              baseMonth={query.month}
              months={query.months}
              periodHrefs={periodHrefs}
            />
          )}
          {current === 'changes' && <ChangesPanelView month={query.month} data={changes} />}
        </div>
      </div>
    </div>
  );
}
