'use client';

import { Bar, BarChart, CartesianGrid, XAxis, YAxis } from 'recharts';
import type { TrendBar } from '../types/statistics.types';

interface TrendChartProps {
  bars: TrendBar[];
  /** 강조할 기준 월 (YYYY-MM) */
  baseMonth: string;
}

interface TickProps {
  x?: number | string;
  y?: number | string;
  payload?: { value: string };
}

const toTenThousand = (value: number) => (value === 0 ? '0' : `${Math.round(value / 10000)}만`);

/**
 * 월별 수입·지출 막대. 바깥 div가 높이를 정해 서버 HTML과 브라우저 첫 렌더의 자리가 같다.
 * 같은 값은 '표로 보기'에서 읽을 수 있어 차트는 보조 기술에서 숨긴다.
 */
export function TrendChartView({ bars, baseMonth }: TrendChartProps) {
  const baseLabel = bars.find((bar) => bar.yearMonth === baseMonth)?.label;

  const renderTick = ({ x, y, payload }: TickProps) => {
    const isBase = payload?.value === baseLabel;
    return (
      <text
        x={x}
        y={Number(y) + 12}
        textAnchor="middle"
        fontSize={10.5}
        fontWeight={isBase ? 700 : 400}
        fill={isBase ? '#1e3a8a' : '#475569'}
      >
        {payload?.value}
      </text>
    );
  };

  return (
    <div aria-hidden="true" className="h-[250px] w-full sm:h-[380px]">
      <BarChart responsive data={bars} style={{ width: '100%', height: '100%' }} margin={{ top: 10, right: 6, bottom: 0, left: 0 }}>
        <CartesianGrid vertical={false} stroke="#e2e8f0" />
        <XAxis dataKey="label" tick={renderTick} tickLine={false} axisLine={false} />
        <YAxis tickFormatter={toTenThousand} tick={{ fontSize: 10, fill: '#475569' }} tickLine={false} axisLine={false} width={46} />
        <Bar dataKey="income" name="수입" fill="#15803d" radius={2} maxBarSize={36} isAnimationActive={false} />
        <Bar dataKey="expense" name="지출" fill="#b91c1c" radius={2} maxBarSize={36} isAnimationActive={false} />
      </BarChart>
    </div>
  );
}
