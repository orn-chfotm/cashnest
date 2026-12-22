import type { ComponentProps } from 'react';
import { CategoryIconView } from '@/features/category/components/CategoryIcon.view';

type IconCode = ComponentProps<typeof CategoryIconView>['icon'];

interface LedgerCategoryIconProps {
  color: string; // #RRGGBB
  icon: string; // BE icon code (the API guarantees one of the known codes)
  className?: string;
}

// The ledger domain keeps the icon code as a plain string (its own types), this narrows it for the category view.
export function LedgerCategoryIconView({ color, icon, className }: LedgerCategoryIconProps) {
  return <CategoryIconView color={color} icon={icon as IconCode} className={className} />;
}
