import type { ComponentProps } from 'react';
import { CategoryIconView } from '@/features/category/components/CategoryIcon.view';

type CategoryIconProps = ComponentProps<typeof CategoryIconView>;

interface CategoryChipProps {
  color: string;
  /** BE가 보낸 아이콘 코드 */
  icon: string;
  className?: string;
}

// 통계 응답의 icon은 string이다. 카테고리 아이콘 view에는 BE가 보증한 코드를 그대로 넘긴다.
export function CategoryChipView({ color, icon, className }: CategoryChipProps) {
  return <CategoryIconView color={color} icon={icon as CategoryIconProps['icon']} className={className} />;
}
