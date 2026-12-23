import type { ComponentProps } from 'react';
import { CategoryIconView } from '@/features/category/components/CategoryIcon.view';

type IconCode = ComponentProps<typeof CategoryIconView>['icon'];

interface LedgerCategoryIconProps {
  color: string; // #RRGGBB
  icon: string; // BE 아이콘 코드(API가 알려진 코드 중 하나임을 보장한다)
  className?: string;
}

// ledger 도메인은 아이콘 코드를 일반 문자열(자체 타입)로 두므로, 카테고리 view용으로 좁힌다.
export function LedgerCategoryIconView({ color, icon, className }: LedgerCategoryIconProps) {
  return <CategoryIconView color={color} icon={icon as IconCode} className={className} />;
}
