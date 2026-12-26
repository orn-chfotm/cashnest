/** 'YYYY-MM' -> 그 달의 1일과 말일(윤년 포함) */
export function getMonthRange(month: string): { from: string; to: string } {
  const [year, monthNumber] = month.split('-').map(Number);
  const lastDay = new Date(Date.UTC(year, monthNumber, 0)).getUTCDate();
  return { from: `${month}-01`, to: `${month}-${String(lastDay).padStart(2, '0')}` };
}

/**
 * 카테고리 지출 -> 거래 검색 화면 이동 URL.
 * 쿼리 이름(type·categoryId·from·to)은 거래 검색의 parseLedgerSearch와 같다.
 */
export function toCategoryExpenseHref(categoryId: number, month: string): string {
  const { from, to } = getMonthRange(month);
  return `/ledgers?type=EXPENSE&categoryId=${categoryId}&from=${from}&to=${to}`;
}
