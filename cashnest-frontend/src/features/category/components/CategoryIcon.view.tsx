import { cn } from '@/shared/lib/utils';
import { CATEGORY_COLORS } from '../lib/categoryColors';
import { CATEGORY_ICONS } from '../lib/categoryIcons';
import type { CategoryColor, CategoryIcon } from '../types/category.types';

interface CategoryIconProps {
  color: CategoryColor;
  icon: CategoryIcon;
  className?: string;
}

// Decorative: the category name is always shown next to it, so it is hidden from assistive technology.
export function CategoryIconView({ color, icon, className }: CategoryIconProps) {
  const Icon = CATEGORY_ICONS[icon];

  return (
    <span
      aria-hidden="true"
      className={cn('inline-flex size-10 shrink-0 items-center justify-center rounded-full', CATEGORY_COLORS[color], className)}
    >
      <Icon className="size-5" />
    </span>
  );
}
