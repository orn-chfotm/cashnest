import 'server-only';
import { serverGet, type ServerResult } from '@/shared/api/server';
import type {
  CategoryExpenseChangesResponse,
  CategoryExpensesResponse,
  MonthlySummaryResponse,
  MonthlyTrendResponse,
} from '../types/statistics.types';

// 모든 조회는 `yearMonth`를 항상 명시해서 보낸다

export function getMonthlySummary(month: string): Promise<ServerResult<MonthlySummaryResponse>> {
  return serverGet<MonthlySummaryResponse>(`/api/statistics/monthly-summary?yearMonth=${month}`);
}

export function getCategoryExpenses(month: string): Promise<ServerResult<CategoryExpensesResponse>> {
  return serverGet<CategoryExpensesResponse>(`/api/statistics/category-expenses?yearMonth=${month}`);
}

export function getMonthlyTrend(month: string, months: number): Promise<ServerResult<MonthlyTrendResponse>> {
  return serverGet<MonthlyTrendResponse>(`/api/statistics/monthly-trend?yearMonth=${month}&months=${months}`);
}

export function getCategoryExpenseChanges(month: string): Promise<ServerResult<CategoryExpenseChangesResponse>> {
  return serverGet<CategoryExpenseChangesResponse>(`/api/statistics/category-expense-changes?yearMonth=${month}`);
}
