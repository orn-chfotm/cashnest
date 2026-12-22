export type LedgerType = 'INCOME' | 'EXPENSE';

// 거래 도메인이 카테고리에서 필요로 하는 형태(여기서 선언하고 import하지 않는다: 구조 규칙 3).
export interface CategoryOption {
  id: number;
  type: LedgerType;
  name: string;
  color: string; // #RRGGBB 대문자 HEX
  icon: string; // 아이콘 코드
}

export interface LedgerTag {
  id: number;
  name: string;
}

export interface LedgerResponse {
  id: number;
  type: LedgerType;
  amount: number;
  ledgerDate: string; // YYYY-MM-DD
  categoryId: number;
  categoryName: string;
  categoryColor: string;
  categoryIcon: string;
  memo: string | null;
  paymentMethod: string | null;
  tags: LedgerTag[];
}

export interface LedgerRequest {
  type: LedgerType;
  categoryId: number;
  amount: number;
  ledgerDate: string;
  memo: string | null;
  paymentMethod: string | null;
  tags: string[];
}

// GET /api/ledgers의 검색 조건. URL이 같은 값을 담는다 (data/01 규칙 4).
export interface LedgerSearch {
  from?: string;
  to?: string;
  type?: LedgerType;
  categoryId?: number;
  tagId?: number;
  keyword?: string;
  page: number;
  size?: number; // 검색 화면 url에는 없다. 홈 날짜 목록은 100을 쓴다
}

export interface TagSuggestion {
  id: number;
  name: string;
  usageCount: number;
  lastUsedAt: string; // ISO-8601 UTC
}

export interface DailySummaryItem {
  date: string; // YYYY-MM-DD
  income: number;
  expense: number;
  count: number;
}

export interface DailySummaryResponse {
  yearMonth: string; // YYYY-MM
  income: number;
  expense: number;
  items: DailySummaryItem[];
}

// 파싱한 뒤의 홈 url 쿼리: 항상 월과 선택한 날짜가 있다 (Q11)
export interface CalendarQuery {
  month: string; // YYYY-MM
  date: string; // YYYY-MM-DD
}

export type LedgerFormStep = 'form' | 'category';
