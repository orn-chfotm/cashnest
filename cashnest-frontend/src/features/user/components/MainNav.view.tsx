'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { cn } from '@/shared/lib/utils';
import { MAIN_MENU, findCurrentMenuKey } from '../lib/mainMenu';
import { MAIN_MENU_ICONS } from './mainMenuIcons';

// 데스크톱(sm 이상) 헤더의 알약 메뉴. 현재 항목은 primary 배경.
export function MainNavView() {
  const currentKey = findCurrentMenuKey(usePathname());

  return (
    <nav aria-label="주 메뉴" className="hidden gap-0.5 rounded-full bg-slate-100 p-[3px] sm:flex">
      {MAIN_MENU.map((item) => {
        const Icon = MAIN_MENU_ICONS[item.key];
        const current = item.key === currentKey;
        return (
          <Link
            key={item.key}
            href={item.href}
            aria-current={current ? 'page' : undefined}
            className={cn(
              'flex items-center gap-1.5 rounded-full px-[18px] py-1.5 text-[13.5px] font-semibold',
              current ? 'bg-primary text-primary-foreground' : 'text-muted-foreground hover:text-foreground',
            )}
          >
            <Icon className="size-4" aria-hidden="true" />
            {item.label}
          </Link>
        );
      })}
    </nav>
  );
}
