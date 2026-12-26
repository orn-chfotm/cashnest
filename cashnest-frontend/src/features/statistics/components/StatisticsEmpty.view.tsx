import { ChartColumn } from 'lucide-react';

interface StatisticsEmptyProps {
  title: string;
  description: string;
}

/** 내용 카드의 빈 상태 안내 */
export function StatisticsEmptyView({ title, description }: StatisticsEmptyProps) {
  return (
    <div className="flex flex-1 flex-col items-center px-2 py-6 text-center text-slate-600">
      <span
        aria-hidden="true"
        className="inline-flex size-11 items-center justify-center rounded-full bg-slate-100"
      >
        <ChartColumn className="size-5" />
      </span>
      <p className="mt-1.5 font-bold text-slate-900">{title}</p>
      <p className="text-[12.5px]">{description}</p>
    </div>
  );
}
