export type CategoryType = 'INCOME' | 'EXPENSE';

export type CategoryColor =
  | 'RED'
  | 'ORANGE'
  | 'YELLOW'
  | 'LIME'
  | 'GREEN'
  | 'TEAL'
  | 'SKY'
  | 'BLUE'
  | 'INDIGO'
  | 'PURPLE'
  | 'PINK'
  | 'GRAY';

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
  color: CategoryColor;
  icon: CategoryIcon;
}

export interface CategoryCreateRequest {
  type: CategoryType;
  name: string;
  color: CategoryColor;
  icon: CategoryIcon;
}

export interface CategoryUpdateRequest {
  name: string;
  color: CategoryColor;
  icon: CategoryIcon;
}
