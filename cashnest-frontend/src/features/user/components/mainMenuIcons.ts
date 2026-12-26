import { CalendarDaysIcon, ChartColumnIcon, SettingsIcon } from 'lucide-react';
import type { MainMenuKey } from '../lib/mainMenu';

// 메뉴 키별 아이콘 (헤더 알약 메뉴와 하단 탭바 공용)
export const MAIN_MENU_ICONS = {
  calendar: CalendarDaysIcon,
  statistics: ChartColumnIcon,
  settings: SettingsIcon,
} satisfies Record<MainMenuKey, unknown>;
