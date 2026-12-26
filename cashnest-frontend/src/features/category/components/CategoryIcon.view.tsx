import { cn } from '@/shared/lib/utils';
import { getIconColorOn } from '../lib/categoryColors';
import { CATEGORY_ICONS } from '../lib/categoryIcons';
import type { CategoryIcon } from '../types/category.types';

interface CategoryIconProps {
  color: string; // #RRGGBB
  icon: CategoryIcon;
  className?: string;
}

// 장식용이다. 옆에 카테고리 이름이 항상 보이므로 보조 기술에는 숨긴다.
// 배경은 사용자가 고른 런타임 색이라 허용되는 유일한 인라인 style이다(UI 규칙 3의 예외).
export function CategoryIconView({ color, icon, className }: CategoryIconProps) {
  // 알 수 없는 코드는 렌더 오류 대신 '기타'에 쓰는 ELLIPSIS로 대체한다. 원·색·크기는 그대로다.
  const Icon = CATEGORY_ICONS[icon] ?? CATEGORY_ICONS.ELLIPSIS;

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
