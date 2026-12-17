import * as lucide from 'lucide-react';
import { describe, expect, it } from 'vitest';
import { CATEGORY_ICONS } from './categoryIcons';

// docs/project/04-data-model.md section 4 icon codes (36) with the lucide-react export name of each
const DOCUMENTED_ICONS: [code: string, lucideName: string][] = [
  ['UTENSILS', 'Utensils'],
  ['COFFEE', 'Coffee'],
  ['BUS', 'Bus'],
  ['HOUSE', 'House'],
  ['SHOPPING_BASKET', 'ShoppingBasket'],
  ['HEART_PULSE', 'HeartPulse'],
  ['CLAPPERBOARD', 'Clapperboard'],
  ['SHOPPING_BAG', 'ShoppingBag'],
  ['BOOK_OPEN', 'BookOpen'],
  ['GIFT', 'Gift'],
  ['PIGGY_BANK', 'PiggyBank'],
  ['ELLIPSIS', 'Ellipsis'],
  ['WALLET', 'Wallet'],
  ['BRIEFCASE', 'Briefcase'],
  ['HAND_COINS', 'HandCoins'],
  ['LANDMARK', 'Landmark'],
  ['CAR', 'Car'],
  ['FUEL', 'Fuel'],
  ['TRAIN', 'Train'],
  ['PLANE', 'Plane'],
  ['SMARTPHONE', 'Smartphone'],
  ['WIFI', 'Wifi'],
  ['SHIRT', 'Shirt'],
  ['SCISSORS', 'Scissors'],
  ['GAMEPAD', 'Gamepad'],
  ['MUSIC', 'Music'],
  ['DUMBBELL', 'Dumbbell'],
  ['PILL', 'Pill'],
  ['BABY', 'Baby'],
  ['DOG', 'Dog'],
  ['BEER', 'Beer'],
  ['PIZZA', 'Pizza'],
  ['RECEIPT', 'Receipt'],
  ['CREDIT_CARD', 'CreditCard'],
  ['COINS', 'Coins'],
  ['TAG', 'Tag'],
];

describe('CATEGORY_ICONS (F9, F10, D4)', () => {
  it('has exactly the 36 documented icon codes in the documented order', () => {
    expect(Object.keys(CATEGORY_ICONS)).toEqual(DOCUMENTED_ICONS.map(([code]) => code));
  });

  it.each(DOCUMENTED_ICONS)('%s maps to the installed lucide-react %s component', (code, lucideName) => {
    const installed = (lucide as Record<string, unknown>)[lucideName];

    expect(installed).toBeDefined();
    expect((CATEGORY_ICONS as Record<string, unknown>)[code]).toBe(installed);
  });
});
