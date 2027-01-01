import type { UploadCategoryOption } from '../types/upload.types';
import type { CandidateItem } from './candidateRows';

export type CandidateView = 'date' | 'category';

export const CANDIDATE_FILTERS = [
  { key: 'all', label: '전체', matches: () => true },
  { key: 'error', label: '! 오류', matches: (item: CandidateItem) => item.errors.length > 0 },
  { key: 'suspected', label: '= 중복 의심', matches: (item: CandidateItem) => item.row.duplicate?.status === 'SUSPECTED' },
  { key: 'unchecked', label: '? 확인 못함', matches: (item: CandidateItem) => item.row.duplicate?.status === 'UNCHECKED' },
  { key: 'typeMissing', label: '유형 없음', matches: (item: CandidateItem) => item.typeMissing },
  { key: 'categoryMissing', label: '카테고리 없음', matches: (item: CandidateItem) => item.categoryMissing },
] as const;

export type CandidateFilter = (typeof CANDIDATE_FILTERS)[number]['key'];

export interface CandidateGroup {
  key: string; // 'need', 'rest', 'none', 카테고리 id
  label: string;
  items: CandidateItem[];
  sum: number;
  category: UploadCategoryOption | null;
}

// 거래일 내림차순, 같으면 파일 순서. 거래일이 없으면 뒤에 둔다
const byDate = (a: CandidateItem, b: CandidateItem) =>
  b.row.values.ledgerDate.localeCompare(a.row.values.ledgerDate) || a.row.rowNumber - b.row.rowNumber;

// 확인 필요 묶음의 순서: 오류, 유형 없음, 중복 의심, 확인 못함
const priority = (item: CandidateItem) => {
  if (item.errors.length > 0) return 0;
  if (item.typeMissing) return 1;
  return item.row.duplicate?.status === 'SUSPECTED' ? 2 : 3;
};

const signedSum = (items: CandidateItem[]) =>
  items.reduce((sum, { row: { values } }) => {
    if (!/^\d+$/.test(values.amount) || !values.type) return sum;
    return sum + (values.type === 'INCOME' ? 1 : -1) * Number(values.amount);
  }, 0);

const group = (
  key: string,
  label: string,
  items: CandidateItem[],
  category: UploadCategoryOption | null = null,
): CandidateGroup => ({ key, label, items, sum: signedSum(items), category });

export function groupCandidates(
  items: CandidateItem[],
  view: CandidateView,
  filter: CandidateFilter,
  categories: UploadCategoryOption[],
): CandidateGroup[] {
  const matches = CANDIDATE_FILTERS.find((candidate) => candidate.key === filter)!.matches;
  const shown = items.filter(matches).sort(byDate);
  const need = shown.filter((item) => item.needsCheck).sort((a, b) => priority(a) - priority(b) || byDate(a, b));
  const rest = shown.filter((item) => !item.needsCheck);

  const groups = [group('need', '확인 필요', need)];
  if (view === 'date') {
    groups.push(group('rest', '', rest));
  } else {
    groups.push(group('none', '카테고리 없음', rest.filter((item) => item.categoryMissing)));
    for (const category of categories) {
      groups.push(
        group(
          String(category.id),
          category.name,
          rest.filter((item) => item.category?.id === category.id),
          category,
        ),
      );
    }
  }
  return groups.filter((candidate) => candidate.items.length > 0);
}
