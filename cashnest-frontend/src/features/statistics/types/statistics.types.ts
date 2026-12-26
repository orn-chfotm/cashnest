// API 계약 §5 통계 응답. 금액은 원 단위 정수다.

/** STAT-01 월 요약 */
export interface MonthlySummaryResponse {
  yearMonth: string;
  income: number;
  expense: number;
  /** income - expense. 음수가 될 수 있다. */
  balance: number;
}

/** STAT-02 항목 */
export interface CategoryExpenseItem {
  categoryId: number;
  categoryName: string;
  /** HEX 색. 차트 색에 쓴다. */
  color: string;
  icon: string;
  amount: number;
  /** BE가 계산한 비율(%, 소수 1자리). FE에서 다시 계산하지 않는다. */
  ratio: number;
}

/** STAT-02 카테고리별 지출 */
export interface CategoryExpensesResponse {
  yearMonth: string;
  totalExpense: number;
  items: CategoryExpenseItem[];
}

/** STAT-03 항목 */
export interface MonthlyTrendItem {
  yearMonth: string;
  income: number;
  expense: number;
}

/** STAT-03 월별 추이 */
export interface MonthlyTrendResponse {
  items: MonthlyTrendItem[];
}

/** STAT-04 항목 */
export interface CategoryExpenseChangeItem {
  categoryId: number;
  categoryName: string;
  color: string;
  icon: string;
  currentAmount: number;
  previousAmount: number;
  /** currentAmount - previousAmount */
  diff: number;
  /** 전월 금액이 0이면 null(신규) */
  changeRate: number | null;
}

/** STAT-04 전월 대비 카테고리별 지출 증감 */
export interface CategoryExpenseChangesResponse {
  yearMonth: string;
  previousYearMonth: string;
  items: CategoryExpenseChangeItem[];
}

/** 통계 화면 URL 상태 */
export type StatisticsMonths = 6 | 12;

/** 통계 화면 탭. URL `?tab=` 값이다. */
export type StatisticsTab = 'category' | 'trend' | 'changes';

export interface StatisticsQuery {
  /** YYYY-MM */
  month: string;
  months: StatisticsMonths;
  /** 없으면 기본 탭(category). 읽을 때는 getStatisticsTab을 쓴다. */
  tab?: StatisticsTab;
}

/** 도넛 차트 조각(라이브러리와 무관한 평범한 객체) */
export interface DonutSlice {
  categoryId: number;
  name: string;
  value: number;
  color: string;
  icon: string;
  ratio: number;
}

/** 월별 추이 막대 항목 */
export interface TrendBar {
  yearMonth: string;
  /** '12월' */
  label: string;
  income: number;
  expense: number;
}

export type ChangeKind = 'increase' | 'decrease' | 'same';

/** 전월 대비 좌우 증감 막대 하나. width는 0~100(%) */
export interface ChangeBar {
  width: number;
  direction: ChangeKind;
}
