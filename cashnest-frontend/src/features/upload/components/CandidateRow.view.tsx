import { memo } from 'react';
import { CategoryIconView } from '@/features/category/components/CategoryIcon.view';
import { cn } from '@/shared/lib/utils';
import { FIELD_LABEL, formatAmount, formatSignedAmount, NO_TYPE_LABEL, TYPE_LABEL } from '../lib/candidateFormat';
import type { CandidateItem, CandidateRow } from '../lib/candidateRows';
import { CandidateBadgeView } from './CandidateBadge.view';
import type { CandidateIconCode } from './CandidateCategoryTiles.view';

// 640px 미만은 표 대신 세 줄 카드다
export const CANDIDATE_GRID =
  'grid grid-cols-[26px_1fr_auto] items-center gap-x-2 gap-y-0.5 px-2.5 sm:grid-cols-[34px_64px_64px_104px_160px_minmax(110px,1fr)_60px_minmax(150px,1.5fr)] sm:gap-2.5 sm:px-3';

// 표시 칸의 설명. 오류가 있으면 이유를, 없으면 중복의 이유를 보인다
function reasonOf({ errors, row }: CandidateItem) {
  if (errors.length > 0) {
    return errors.map(({ field, reason }) => `${FIELD_LABEL[field]}: ${reason}`).join(', ');
  }
  if (!row.duplicate) return '';
  if (row.duplicate.reason) return row.duplicate.reason;
  const match = row.duplicate.matches[0];
  return match ? `비슷한 거래 ${match.ledgerDate.slice(5)} ${formatAmount(match.amount)}` : '';
}

interface CandidateRowProps {
  item: CandidateItem;
  selected: boolean;
  current: boolean;
  onToggle: (rowNumbers: number[], on: boolean) => void;
  onOpen: (row: CandidateRow) => void;
}

function Row({ item, selected, current, onToggle, onOpen }: CandidateRowProps) {
  const { row, category, errors, typeMissing } = item;
  const { values, excluded, duplicate } = row;
  const struck = excluded && 'text-muted-foreground line-through';
  const aiPicked = row.recommended && values.categoryId === row.original.categoryId;

  return (
    <div
      role="group"
      aria-label={`${row.rowNumber}행`}
      tabIndex={0}
      onClick={() => onOpen(row)}
      onKeyDown={(event) => {
        if (event.key === 'Enter' && event.target === event.currentTarget) onOpen(row);
      }}
      className={cn(
        CANDIDATE_GRID,
        'min-h-[34px] cursor-pointer border-b py-1.5 hover:bg-muted sm:py-0.5',
        selected && 'bg-blue-50',
        current && 'bg-blue-100',
      )}
    >
      <span className="row-span-3 sm:row-span-1" onClick={(event) => event.stopPropagation()}>
        <input
          type="checkbox"
          aria-label={`${row.rowNumber}행 선택`}
          checked={selected}
          onChange={(event) => onToggle([row.rowNumber], event.target.checked)}
          className="size-4 accent-primary"
        />
      </span>
      <span title={values.ledgerDate} className={cn('col-start-3 row-start-2 text-right sm:col-auto sm:row-auto sm:text-left', struck)}>
        {values.ledgerDate.slice(5)}
      </span>
      <span className={cn('hidden sm:block', !typeMissing && struck)}>
        {values.type ? TYPE_LABEL[values.type] : <CandidateBadgeView tone="missing">{NO_TYPE_LABEL}</CandidateBadgeView>}
      </span>
      <span
        className={cn(
          'col-start-3 row-start-1 whitespace-nowrap text-right font-bold sm:col-auto sm:row-auto',
          values.type === 'INCOME' ? 'text-green-700' : values.type === 'EXPENSE' && 'text-red-700',
          struck,
        )}
      >
        {formatSignedAmount(values.amount, values.type)}
      </span>
      <span className="col-start-2 row-start-2 flex min-w-0 items-center gap-1.5 sm:col-auto sm:row-auto">
        {category ? (
          <>
            <CategoryIconView color={category.color} icon={category.icon as CandidateIconCode} className="size-[18px] [&>svg]:size-2.5" />
            <span className={cn('truncate', struck)}>{category.name}</span>
            {aiPicked && <CandidateBadgeView tone="ai">AI</CandidateBadgeView>}
          </>
        ) : (
          <CandidateBadgeView tone="missing">카테고리 없음</CandidateBadgeView>
        )}
      </span>
      <span className={cn('col-start-2 row-start-1 truncate font-bold sm:col-auto sm:row-auto sm:font-normal', struck)}>
        {values.memo}
      </span>
      <span className={cn('hidden truncate sm:block', struck)}>{values.paymentMethod}</span>
      <span className="col-span-2 col-start-2 flex min-w-0 flex-wrap items-center gap-1 sm:col-span-1 sm:col-auto sm:flex-nowrap">
        {errors.length > 0 && <CandidateBadgeView tone="error">! 오류</CandidateBadgeView>}
        {/* 휴대폰은 유형 칸이 없어 여기에 보인다 */}
        {typeMissing && (
          <span className="sm:hidden">
            <CandidateBadgeView tone="missing">{NO_TYPE_LABEL}</CandidateBadgeView>
          </span>
        )}
        {duplicate?.status === 'SUSPECTED' && <CandidateBadgeView tone="suspected">= 중복 의심</CandidateBadgeView>}
        {duplicate?.status === 'UNCHECKED' && <CandidateBadgeView tone="unchecked">? 확인 못함</CandidateBadgeView>}
        {excluded && <b className="whitespace-nowrap text-xs text-muted-foreground">저장에서 뺌</b>}
        <span className="min-w-0 truncate text-xs text-muted-foreground" title={reasonOf(item)}>
          {reasonOf(item)}
        </span>
      </span>
    </div>
  );
}

export const CandidateRowView = memo(Row);
