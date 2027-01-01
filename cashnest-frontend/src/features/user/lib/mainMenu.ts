export type MainMenuKey = 'calendar' | 'statistics' | 'settings';

export interface MainMenuItem {
  key: MainMenuKey;
  label: string;
  href: string;
  // 현재 위치로 보는 경로 접두어(하위 경로 포함)
  prefixes: string[];
}

// 헤더 알약 메뉴와 모바일 하단 탭바가 함께 쓰는 메뉴 목록
export const MAIN_MENU: MainMenuItem[] = [
  { key: 'calendar', label: '캘린더', href: '/calendar', prefixes: ['/calendar', '/ledgers', '/uploads'] },
  { key: 'statistics', label: '통계', href: '/statistics', prefixes: ['/statistics'] },
  { key: 'settings', label: '설정', href: '/settings', prefixes: ['/settings'] },
];

// 경로가 속한 메뉴를 찾는다. 접두어와 같거나 접두어 + '/' 로 시작할 때만 일치한다.
export function findCurrentMenuKey(pathname: string): MainMenuKey | null {
  const path = pathname.split(/[?#]/)[0];
  const found = MAIN_MENU.find((item) =>
    item.prefixes.some((prefix) => path === prefix || path.startsWith(`${prefix}/`)),
  );
  return found ? found.key : null;
}
