import { cn } from '@/shared/lib/utils';
import { getIconColorOn } from '../lib/categoryColors';
import { CATEGORY_ICONS } from '../lib/categoryIcons';
import type { CategoryIcon } from '../types/category.types';

interface CategoryIconProps {
  color: string; // #RRGGBB
  icon: CategoryIcon;
  className?: string;
}

// Decorative: the category name is always shown next to it, so it is hidden from assistive technology.
// The background is a user-chosen runtime color, so it is the one inline style allowed (UI rule 3 exception).
export function CategoryIconView({ color, icon, className }: CategoryIconProps) {
  const Icon = CATEGORY_ICONS[icon];

  return (
    <span
      aria-hidden="true"
      style={{ backgroundColor: color }}
      className={cn(
        'inline-flex size-10 shrink-0 items-center justify-center rounded-full ring-1 ring-slate-900/15',
        getIconColorOn(color) === 'light' ? 'text-white' : 'text-slate-900',
        className,
      )}
    >
      <Icon className="size-5" />
    </span>
  );
}
