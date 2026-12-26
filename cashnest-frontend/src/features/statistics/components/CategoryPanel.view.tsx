import Link from 'next/link';
import { toDonutSlices } from '../lib/statisticsChart';
import { formatRatio, formatWon } from '../lib/statisticsFormat';
import { toCategoryExpenseHref } from '../lib/statisticsLink';
import type { CategoryExpensesResponse } from '../types/statistics.types';
import { CategoryChartView } from './CategoryChart.view';
import { CategoryChipView } from './CategoryChip.view';
import { StatisticsEmptyView } from './StatisticsEmpty.view';

interface CategoryPanelProps {
  month: string;
  data: CategoryExpensesResponse;
}

/** 카테고리 탭: 도넛 + 항목 목록(거래 검색으로 이동) */
export function CategoryPanelView({ month, data }: CategoryPanelProps) {
  const slices = toDonutSlices(data.items);
  const isEmpty = slices.length === 0;

  return (
    <div className="flex flex-col items-center gap-2 sm:flex-row sm:gap-[30px]">
      <CategoryChartView slices={slices} totalLabel={formatWon(data.totalExpense)} />
      <p className="sr-only">총 지출 {formatWon(data.totalExpense)}</p>
      {isEmpty ? (
        <StatisticsEmptyView title="이번 달 지출이 없습니다" description="거래를 등록하면 카테고리별 비중이 표시됩니다." />
      ) : (
        <ul className="w-full flex-1">
          {slices.map((slice) => (
            <li key={slice.categoryId} className="border-b border-slate-200 last:border-b-0">
              <Link
                href={toCategoryExpenseHref(slice.categoryId, month)}
                scroll={false}
                className="block py-1.5 hover:bg-slate-50"
              >
                <span className="flex items-center gap-2.5">
                  <CategoryChipView color={slice.color} icon={slice.icon} className="size-[26px] sm:size-[30px]" />
                  <span className="flex-1 text-[13.5px] font-bold">{slice.name}</span>
                  <span className="text-[12.5px] text-slate-600">{formatRatio(slice.ratio)}</span>
                  <span className="w-[84px] text-right text-[13px] font-semibold sm:w-[92px]">{formatWon(slice.value)}</span>
                  <span aria-hidden="true" className="text-slate-600">
                    ›
                  </span>
                </span>
                <svg aria-hidden="true" className="ml-9 mt-1 block h-1 w-[calc(100%-2.25rem)] sm:ml-10 sm:w-[calc(100%-2.5rem)]">
                  <rect width="100%" height="100%" rx="2" fill="#e2e8f0" />
                  <rect width={`${slice.ratio}%`} height="100%" rx="2" fill={slice.color} />
                </svg>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
