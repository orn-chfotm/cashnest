export type LedgerType = 'INCOME' | 'EXPENSE';

// The shape the ledger domain needs from a category (declared here, not imported: structure rule 3).
export interface CategoryOption {
  id: number;
  type: LedgerType;
  name: string;
  color: string; // #RRGGBB uppercase HEX
  icon: string; // icon code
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

// Search condition of GET /api/ledgers. The URL carries the same values (data/01 rule 4).
export interface LedgerSearch {
  from?: string;
  to?: string;
  type?: LedgerType;
  categoryId?: number;
  tagId?: number;
  keyword?: string;
  page: number;
  size?: number; // not in the search screen url; the home day list uses 100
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

// Home url query after parsing: always a month and a selected date (Q11)
export interface CalendarQuery {
  month: string; // YYYY-MM
  date: string; // YYYY-MM-DD
}

export type LedgerFormStep = 'form' | 'category';
