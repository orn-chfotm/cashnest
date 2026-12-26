'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { cn } from '@/shared/lib/utils';
import { MAIN_MENU, findCurrentMenuKey } from '../lib/mainMenu';
import { MAIN_MENU_ICONS } from './mainMenuIcons';

// 모바일(sm 미만) 하단 탭바. 60px, 현재 탭은 primary 색·굵게 + 상단 3px 인디케이터.
// z-40: 캘린더 하단 패널(z-30) 위, 대화상자(z-50) 아래.
export function MainTabBarView() {
  const currentKey = findCurrentMenuKey(usePathname());

  return (
    <nav
      aria-label="하단 메뉴"
      className="fixed inset-x-0 bottom-0 z-40 grid h-[60px] grid-cols-3 border-t bg-background shadow-[0_-2px_8px_rgba(15,23,42,0.08)] sm:hidden"
    >
      {MAIN_MENU.map((item) => {
        const Icon = MAIN_MENU_ICONS[item.key];
        const current = item.key === currentKey;
        return (
          <Link
            key={item.key}
            href={item.href}
            aria-current={current ? 'page' : undefined}
            className={cn(
              'flex flex-col items-center justify-center gap-0.5 border-t-[3px] text-[11.5px]',
              current ? 'border-primary font-bold text-primary' : 'border-transparent text-muted-foreground',
            )}
          >
            <Icon className="size-[22px]" aria-hidden="true" />
            {item.label}
          </Link>
        );
      })}
    </nav>
  );
}
