import type {
  CategoryExpenseItem,
  DonutSlice,
  MonthlyTrendItem,
  TrendBar,
} from '../types/statistics.types';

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
