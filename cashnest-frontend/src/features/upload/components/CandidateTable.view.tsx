import { CategoryIconView } from '@/features/category/components/CategoryIcon.view';
import { cn } from '@/shared/lib/utils';
import { CANDIDATE_PAGE_SIZE, type CandidateReview } from '../hooks/useCandidateReview';
import { formatCount, formatSum } from '../lib/candidateFormat';
import type { CandidateItem } from '../lib/candidateRows';
import type { CandidateIconCode } from './CandidateCategoryTiles.view';
import { CANDIDATE_GRID, CandidateRowView } from './CandidateRow.view';

const numbersOf = (items: CandidateItem[]) => items.map((item) => item.row.rowNumber);

export function CandidateTableView({ review }: { review: CandidateReview }) {
  const { groups, order, selected, openGroups, shown, popup, toggle, openRow } = review;
  const allSelected = (items: CandidateItem[]) =>
    items.length > 0 && items.every((item) => selected.has(item.row.rowNumber));
  const currentRow = popup?.item.row.rowNumber;

  return (
    <div className="rounded-xl border bg-background">
      <div className={cn(CANDIDATE_GRID, 'sticky top-0 z-10 rounded-t-xl border-b bg-slate-100 py-1.5 text-xs font-bold text-muted-foreground')}>
        <span>
          <input
            type="checkbox"
            aria-label="보이는 조건 전체 선택"
            checked={allSelected(order)}
            onChange={(event) => toggle(numbersOf(order), event.target.checked)}
            className="size-4 accent-primary"
          />
        </span>
        <span className="sm:hidden">전체 선택</span>
        {['날짜', '유형', '금액', '카테고리', '메모', '결제', '표시'].map((title) => (
          <span key={title} className={cn('hidden sm:block', title === '금액' && 'text-right')}>
            {title}
          </span>
        ))}
      </div>

      {groups.length === 0 && <p className="p-10 text-center">해당하는 거래가 없습니다.</p>}
      {groups.map(({ key, label, items, sum, category }) => {
        const plain = key === 'rest'; // 날짜순 보기의 나머지는 머리 없이 모두 보인다
        const isOpen = plain || openGroups.has(key);
        const limit = plain || key === 'need' ? items.length : (shown[key] ?? CANDIDATE_PAGE_SIZE);
        return (
          <section key={key}>
            {!plain && (
              <div
                className={cn(
                  'flex min-h-[38px] items-center gap-2.5 border-b px-3 font-bold',
                  key === 'need' ? 'bg-red-50' : 'bg-slate-100',
                )}
              >
                <input
                  type="checkbox"
                  aria-label={`${label} 전체 선택`}
                  checked={allSelected(items)}
                  onChange={(event) => toggle(numbersOf(items), event.target.checked)}
                  className="size-4 accent-primary"
                />
                <button
                  type="button"
                  aria-expanded={isOpen}
                  onClick={() => review.toggleGroup(key)}
                  className="flex min-h-[38px] min-w-0 flex-1 items-center gap-2 text-left"
                >
                  <span aria-hidden="true">{isOpen ? '▾' : '▸'}</span>
                  {category && (
                    <CategoryIconView color={category.color} icon={category.icon as CandidateIconCode} className="size-[18px] [&>svg]:size-2.5" />
                  )}
                  <span>
                    {label} {formatCount(items.length)}건
                  </span>
                  {key === 'need' ? (
                    <span className="truncate text-xs font-normal text-muted-foreground">
                      맨 위에 고정 · 정리하면 원래 자리로 내려갑니다
                    </span>
                  ) : (
                    <span className="ml-auto text-xs text-muted-foreground">{formatSum(sum)}</span>
                  )}
                </button>
              </div>
            )}
            {isOpen &&
              items.slice(0, limit).map((item) => (
                <CandidateRowView
                  key={item.row.rowNumber}
                  item={item}
                  selected={selected.has(item.row.rowNumber)}
                  current={currentRow === item.row.rowNumber}
                  onToggle={toggle}
                  onOpen={openRow}
                />
              ))}
            {isOpen && items.length > limit && (
              <button
                type="button"
                onClick={() => review.showMore(key)}
                className="w-full border-b py-2 text-sm font-bold text-primary"
              >
                50건 더 보기 ({formatCount(limit)} / {formatCount(items.length)})
              </button>
            )}
          </section>
        );
      })}
    </div>
  );
}
