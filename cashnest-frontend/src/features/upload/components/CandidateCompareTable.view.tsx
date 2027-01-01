import { cn } from '@/shared/lib/utils';
import { formatCount, type CandidateCompare } from '../lib/candidateFormat';

export function CandidateCompareTableView({ compare }: { compare: CandidateCompare }) {
  return (
    <div>
      <div className="overflow-x-auto">
        <table className="w-full border text-[13px]">
          <thead>
            <tr className="bg-slate-100 text-xs text-muted-foreground">
              <th className="border-b px-2.5 py-1 text-left">
                <span className="sr-only">항목</span>
              </th>
              {compare.columns.map((column, index) => (
                <th key={index} className="border-b px-2.5 py-1 text-left">
                  {column}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {compare.rows.map(({ label, cells }) => (
              <tr key={label}>
                <th scope="row" className="whitespace-nowrap border-b px-2.5 py-1 text-left font-normal">
                  {label}
                </th>
                {cells.map((cell, index) => (
                  <td
                    key={index}
                    // 이 행과 같은 값은 강조한다
                    className={cn('border-b px-2.5 py-1', index > 0 && cell !== '' && cell === cells[0] && 'bg-amber-50 font-bold')}
                  >
                    {cell}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {compare.more > 0 && <p className="mt-1 text-xs text-muted-foreground">외 {formatCount(compare.more)}건</p>}
    </div>
  );
}
