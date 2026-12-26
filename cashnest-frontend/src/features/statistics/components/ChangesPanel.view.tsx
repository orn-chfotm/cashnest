import Link from 'next/link';
import { toChangeBars } from '../lib/statisticsChart';
import { formatChangeRate, formatDiff, formatWon, getChangeKind } from '../lib/statisticsFormat';
import { toCategoryExpenseHref } from '../lib/statisticsLink';
import type { CategoryExpenseChangesResponse, ChangeKind } from '../types/statistics.types';
import { CategoryChipView } from './CategoryChip.view';
import { StatisticsEmptyView } from './StatisticsEmpty.view';

interface ChangesPanelProps {
  month: string;
  data: CategoryExpenseChangesResponse;
}

// 증가는 빨강, 감소는 파랑, 같으면 회색. 색만으로 구분하지 않도록 ▲▼와 부호를 함께 쓴다.
const KIND_TEXT_CLASS: Record<ChangeKind, string> = {
  increase: 'text-[#b91c1c]',
  decrease: 'text-[#1d4ed8]',
  same: 'text-slate-600',
};
const KIND_FILL: Record<ChangeKind, string> = {
  increase: '#b91c1c',
  decrease: '#1d4ed8',
  same: '#94a3b8',
};
const KIND_ARROW: Record<ChangeKind, string> = { increase: '▲', decrease: '▼', same: '–' };

const monthNumber = (yearMonth: string) => Number(yearMonth.slice(5, 7));

/** 전월 대비 탭: |변화액| 큰 순 목록(BE 정렬 그대로). 항목은 기준 월 범위의 거래 검색으로 이동한다. */
export function ChangesPanelView({ month, data }: ChangesPanelProps) {
  if (data.items.length === 0) {
    return <StatisticsEmptyView title="비교할 지출이 없습니다" description="이번 달·전월 모두 지출 거래가 없습니다." />;
  }
  const bars = toChangeBars(data.items.map((item) => item.diff));

  return (
    <div>
      <p className="mb-0.5 text-[12.5px] text-slate-600">
        {monthNumber(data.previousYearMonth)}월 → {monthNumber(data.yearMonth)}월 · |변화액| 큰 순
      </p>
      <ul>
        {data.items.map((item, index) => {
          const kind = getChangeKind(item.diff);
          const bar = bars[index];
          return (
            <li key={item.categoryId} className="border-b border-slate-200 last:border-b-0">
              <Link
                href={toCategoryExpenseHref(item.categoryId, month)}
                scroll={false}
                className="flex items-center gap-2.5 py-1.5 hover:bg-slate-50 sm:py-[9px]"
              >
                <CategoryChipView color={item.color} icon={item.icon} className="size-[26px] sm:size-[30px]" />
                <span className="min-w-0 flex-1">
                  <span className="block text-[13.5px] font-bold">{item.categoryName}</span>
                  <span className="block text-[11.5px] text-slate-600">
                    {formatWon(item.currentAmount)} · 전월 {formatWon(item.previousAmount)}
                  </span>
                </span>
                <svg aria-hidden="true" className="hidden h-3 w-[150px] shrink-0 sm:block">
                  <rect x="50%" y="-2" width="1" height="16" fill="#94a3b8" />
                  {kind !== 'same' && (
                    <rect
                      x={`${kind === 'increase' ? 50 : 50 - bar.width / 2}%`}
                      y="2"
                      width={`${bar.width / 2}%`}
                      height="8"
                      rx="3"
                      fill={KIND_FILL[kind]}
                    />
                  )}
                </svg>
                <span className="min-w-[92px] text-right sm:min-w-[120px]">
                  <span className={`block text-[13px] font-bold ${KIND_TEXT_CLASS[kind]}`}>
                    {KIND_ARROW[kind]} {formatDiff(item.diff)}
                  </span>
                  {item.changeRate === null ? (
                    <span className="inline-block rounded-full bg-violet-100 px-2 text-xs font-bold text-violet-800">
                      {formatChangeRate(item.changeRate)}
                    </span>
                  ) : (
                    <span className={`block text-[12.5px] font-bold ${KIND_TEXT_CLASS[kind]}`}>
                      {formatChangeRate(item.changeRate)}
                    </span>
                  )}
                </span>
                <span aria-hidden="true" className="text-sm text-slate-600">
                  ›
                </span>
              </Link>
            </li>
          );
        })}
      </ul>
    </div>
  );
}
