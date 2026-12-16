import type { CategoryColor } from '../types/category.types';

// Full class names must be written out so Tailwind can find them (no string assembly).
export const CATEGORY_COLORS: Record<CategoryColor, string> = {
  RED: 'bg-red-100 text-red-600',
  ORANGE: 'bg-orange-100 text-orange-600',
  YELLOW: 'bg-yellow-100 text-yellow-600',
  LIME: 'bg-lime-100 text-lime-600',
  GREEN: 'bg-green-100 text-green-600',
  TEAL: 'bg-teal-100 text-teal-600',
  SKY: 'bg-sky-100 text-sky-600',
  BLUE: 'bg-blue-100 text-blue-600',
  INDIGO: 'bg-indigo-100 text-indigo-600',
  PURPLE: 'bg-purple-100 text-purple-600',
  PINK: 'bg-pink-100 text-pink-600',
  GRAY: 'bg-gray-100 text-gray-600',
};
