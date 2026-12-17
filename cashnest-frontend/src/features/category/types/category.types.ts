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
  color: string; // #RRGGBB uppercase HEX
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

// Query of DELETE /api/categories/{id}: how to handle the ledgers that use the category
export interface CategoryDeleteOptions {
  ledgerAction?: LedgerAction;
  targetCategoryId?: number; // only with MOVE
}
