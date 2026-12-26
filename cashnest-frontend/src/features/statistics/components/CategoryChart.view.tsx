'use client';

import { Pie, PieChart } from 'recharts';
import type { DonutSlice } from '../types/statistics.types';

interface CategoryChartProps {
  slices: DonutSlice[];
  /** 도넛 가운데 금액 (예: '1,284,500원') */
  totalLabel: string;
}

const EMPTY_RING = [{ name: '지출 없음', value: 1, fill: '#e2e8f0' }];

/**
 * 카테고리별 지출 도넛. 바깥 div가 크기를 정하므로 SVG를 그리기 전(서버 HTML)에도 자리 높이가 같다.
 * 같은 값은 옆 목록에서도 읽을 수 있어 차트는 보조 기술에서 숨긴다.
 */
export function CategoryChartView({ slices, totalLabel }: CategoryChartProps) {
  const data =
    slices.length === 0 ? EMPTY_RING : slices.map((slice) => ({ name: slice.name, value: slice.value, fill: slice.color }));

  return (
    <div aria-hidden="true" className="relative size-[170px] shrink-0 sm:size-[250px]">
      <PieChart responsive style={{ width: '100%', aspectRatio: 1 }}>
        <Pie
          data={data}
          dataKey="value"
          nameKey="name"
          innerRadius="70%"
          outerRadius="100%"
          startAngle={90}
          endAngle={-270}
          paddingAngle={slices.length > 1 ? 1 : 0}
          stroke="none"
          isAnimationActive={false}
        />
      </PieChart>
      <div className="absolute inset-0 flex flex-col items-center justify-center text-center">
        <span className="text-[12.5px] text-slate-600">총 지출</span>
        <strong className="text-[15px] sm:text-xl">{totalLabel}</strong>
      </div>
    </div>
  );
}
