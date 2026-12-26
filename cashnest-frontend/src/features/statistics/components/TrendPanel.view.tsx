'use client';

import Link from 'next/link';
import { useState } from 'react';
import { cn } from '@/shared/lib/utils';
import { formatWon } from '../lib/statisticsFormat';
import type { StatisticsMonths, TrendBar } from '../types/statistics.types';
import { TrendChartView } from './TrendChart.view';

interface TrendPanelProps {
  bars: TrendBar[];
  /** 강조할 기준 월 (YYYY-MM) */
  baseMonth: string;
  months: StatisticsMonths;
  /** 6개월·12개월 전환 링크 (month·tab 유지) */
  periodHrefs: Record<StatisticsMonths, string>;
}

const PERIODS: StatisticsMonths[] = [6, 12];

/** 월별 추이 탭: 기간 전환(링크), 막대 차트, 표로 보기 */
export function TrendPanelView({ bars, baseMonth, months, periodHrefs }: TrendPanelProps) {
  const [isTable, setIsTable] = useState(false);

  return (
    <div>
      <div className="mb-1.5 flex items-center justify-between">
        <span className="text-[12.5px] text-slate-600">수입 · 지출 (기준 월 강조)</span>
        <div className="flex items-center gap-2.5">
          <button
            type="button"
            aria-pressed={isTable}
            onClick={() => setIsTable((value) => !value)}
            className="text-[12.5px] font-semibold text-primary underline"
          >
            표로 보기
          </button>
          <div className="inline-flex overflow-hidden rounded-full border border-[#8493a8] bg-white">
            {PERIODS.map((period) => (
              <Link
                key={period}
                href={periodHrefs[period]}
                scroll={false}
                aria-current={period === months ? 'true' : undefined}
                className={cn(
                  'px-3 py-[3px] text-[12.5px] font-semibold',
                  period === months ? 'bg-primary text-primary-foreground' : 'text-slate-600',
                )}
              >
                {period}개월
              </Link>
            ))}
          </div>
        </div>
      </div>

      {isTable ? (
        <table className="w-full text-[13px]">
          <caption className="sr-only">월별 수입·지출</caption>
          <thead>
            <tr className="border-b border-slate-200 text-left text-slate-600">
              <th scope="col" className="py-1.5 font-semibold">월</th>
              <th scope="col" className="py-1.5 text-right font-semibold">수입</th>
              <th scope="col" className="py-1.5 text-right font-semibold">지출</th>
            </tr>
          </thead>
          <tbody>
            {bars.map((bar) => (
              <tr key={bar.yearMonth} className="border-b border-slate-200 last:border-b-0">
                <th scope="row" className={cn('py-1.5 text-left', bar.yearMonth === baseMonth ? 'font-bold text-primary' : 'font-normal')}>
                  {bar.label}
                </th>
                <td className="py-1.5 text-right text-[#15803d]">{formatWon(bar.income)}</td>
                <td className="py-1.5 text-right text-[#b91c1c]">{formatWon(bar.expense)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      ) : (
        <>
          <TrendChartView bars={bars} baseMonth={baseMonth} />
          <p className="mt-0.5 flex justify-center gap-3 text-[12.5px] text-slate-600">
            <span className="flex items-center gap-1">
              <span aria-hidden="true" className="inline-block size-1.5 rounded-full bg-[#15803d]" /> 수입
            </span>
            <span className="flex items-center gap-1">
              <span aria-hidden="true" className="inline-block size-1.5 rounded-full bg-[#b91c1c]" /> 지출
            </span>
          </p>
        </>
      )}
    </div>
  );
}
