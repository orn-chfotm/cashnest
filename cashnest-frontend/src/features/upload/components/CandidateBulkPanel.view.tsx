import { Button } from '@/shared/ui/button';
import type { CandidateReview } from '../hooks/useCandidateReview';
import { formatCount } from '../lib/candidateFormat';
import type { UploadCategoryOption } from '../types/upload.types';
import { CandidateCategoryTilesView } from './CandidateCategoryTiles.view';

const HINT = <span className="font-normal text-muted-foreground">누르면 바로 적용</span>;

/** 여러 행을 골랐을 때의 칸. 지출, 수입, 유형 없음을 따로 지정한다. */
export function CandidateBulkPanelView({
  review,
  categories,
}: {
  review: CandidateReview;
  categories: UploadCategoryOption[];
}) {
  const { selectedItems, assignSelected } = review;
  const total = formatCount(selectedItems.length);
  const countOf = (type: string) => selectedItems.filter((item) => item.row.values.type === type).length;
  const expense = countOf('EXPENSE');
  const income = countOf('INCOME');
  const none = countOf('');
  const expenseCategories = categories.filter((category) => category.type === 'EXPENSE');
  const incomeCategories = categories.filter((category) => category.type === 'INCOME');

  return (
    <aside
      aria-label="여러 건 한 번에 처리"
      className="fixed inset-x-0 bottom-[116px] z-30 max-h-[55vh] space-y-3 overflow-y-auto rounded-t-2xl border-t bg-background p-3.5 shadow-lg sm:sticky sm:inset-auto sm:top-0 sm:z-auto sm:max-h-screen sm:w-[360px] sm:shrink-0 sm:self-start sm:rounded-none sm:border-t-0 sm:border-l sm:shadow-none"
    >
      <div className="flex items-center justify-between">
        <b className="text-base">{total}건 선택됨</b>
        <Button type="button" variant="outline" onClick={review.clearSelection}>
          선택 해제
        </Button>
      </div>
      {expense > 0 && (
        <CandidateCategoryTilesView
          label={`지출 ${formatCount(expense)}건의 카테고리`}
          hint={HINT}
          categories={expenseCategories}
          onSelect={(category) => assignSelected(category, 'EXPENSE')}
        />
      )}
      {income > 0 && (
        <CandidateCategoryTilesView
          label={`수입 ${formatCount(income)}건의 카테고리`}
          hint={HINT}
          categories={incomeCategories}
          onSelect={(category) => assignSelected(category, 'INCOME')}
        />
      )}
      {none > 0 && (
        <>
          <CandidateCategoryTilesView
            label={`유형 없음 ${formatCount(none)}건의 지출 카테고리`}
            hint={HINT}
            categories={expenseCategories}
            onSelect={(category) => assignSelected(category, '')}
          />
          <CandidateCategoryTilesView
            label={`유형 없음 ${formatCount(none)}건의 수입 카테고리`}
            hint={HINT}
            categories={incomeCategories}
            onSelect={(category) => assignSelected(category, '')}
          />
        </>
      )}
      <div className="grid grid-cols-2 gap-2.5">
        <Button type="button" variant="outline" className="border-red-200 bg-red-50 text-red-700" onClick={() => review.excludeSelected(true)}>
          {total}건 빼기
        </Button>
        <Button type="button" variant="outline" onClick={() => review.excludeSelected(false)}>
          다시 넣기
        </Button>
      </div>
    </aside>
  );
}
