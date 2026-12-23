export type CategoryType = 'INCOME' | 'EXPENSE';

export type CategoryIcon =
  | 'UTENSILS'
  | 'COFFEE'
  | 'BUS'
  | 'HOUSE'
  | 'SHOPPING_BASKET'
  | 'HEART_PULSE'
  | 'CLAPPERBOARD'
  | 'SHOPPING_BAG'
  | 'BOOK_OPEN'
  | 'GIFT'
  | 'PIGGY_BANK'
  | 'ELLIPSIS'
  | 'WALLET'
  | 'BRIEFCASE'
  | 'HAND_COINS'
  | 'LANDMARK'
  | 'CAR'
  | 'FUEL'
  | 'TRAIN'
  | 'PLANE'
  | 'SMARTPHONE'
  | 'WIFI'
  | 'SHIRT'
  | 'SCISSORS'
  | 'GAMEPAD'
  | 'MUSIC'
  | 'DUMBBELL'
  | 'PILL'
  | 'BABY'
  | 'DOG'
  | 'BEER'
  | 'PIZZA'
  | 'RECEIPT'
  | 'CREDIT_CARD'
  | 'COINS'
  | 'TAG';

export interface Category {
  id: number;
  type: CategoryType;
  name: string;
  color: string; // #RRGGBB 대문자 HEX
  icon: CategoryIcon;
}

export interface CategoryCreateRequest {
  type: CategoryType;
  name: string;
  color: string;
  icon: CategoryIcon;
}

export interface CategoryUpdateRequest {
  name: string;
  color: string;
  icon: CategoryIcon;
}

export type LedgerAction = 'MOVE' | 'DELETE';

export interface LedgerCount {
  ledgerCount: number;
}

// DELETE /api/categories/{id}의 쿼리: 해당 카테고리를 쓰는 거래를 어떻게 처리할지
export interface CategoryDeleteOptions {
  ledgerAction?: LedgerAction;
  targetCategoryId?: number; // MOVE일 때만
}
