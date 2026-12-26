import type {
  CategoryExpenseItem,
  ChangeBar,
  DonutSlice,
  MonthlyTrendItem,
  TrendBar,
} from '../types/statistics.types';
import { getChangeKind } from './statisticsFormat';

/** 증감 금액들 -> 좌우 막대. 가장 큰 |diff|가 100%다(화면 표시용 비율). */
export function toChangeBars(diffs: number[]): ChangeBar[] {
  const max = Math.max(0, ...diffs.map((diff) => Math.abs(diff)));
  return diffs.map((diff) => ({
    width: max === 0 ? 0 : (Math.abs(diff) / max) * 100,
    direction: getChangeKind(diff),
  }));
}

/** 카테고리별 지출 -> 도넛 조각. BE 정렬·ratio를 그대로 유지한다. */
export function toDonutSlices(items: CategoryExpenseItem[]): DonutSlice[] {
  return items.map((item) => ({
    categoryId: item.categoryId,
    name: item.categoryName,
    value: item.amount,
    color: item.color,
    icon: item.icon,
    ratio: item.ratio,
  }));
}

/** 월별 추이 -> 막대 항목. 순서(오래된 달부터)를 유지하고 '12월' 라벨을 붙인다. */
export function toTrendBars(items: MonthlyTrendItem[]): TrendBar[] {
  return items.map((item) => ({
    yearMonth: item.yearMonth,
    label: `${Number(item.yearMonth.slice(5, 7))}월`,
    income: item.income,
    expense: item.expense,
  }));
}
