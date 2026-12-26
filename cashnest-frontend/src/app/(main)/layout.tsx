import type { ReactNode } from 'react';
import { fetchMe } from '@/features/user/api/user.server.api';
import { MainHeaderView } from '@/features/user/components/MainHeader.view';
import { MainTabBarView } from '@/features/user/components/MainTabBar.view';

// 로그인 후 공통 레이아웃: 헤더(데스크톱 알약 메뉴)와 모바일 하단 탭바.
export default async function MainLayout({ children }: { children: ReactNode }) {
  const result = await fetchMe();
  if (!result.ok) {
    throw new Error(`fetchMe failed: ${result.status}`);
  }

  return (
    <div className="flex min-h-screen flex-col" data-app-shell="main">
      <MainHeaderView email={result.data.email} />
      <main className="flex-1 bg-muted/30 pb-[60px] sm:pb-0">{children}</main>
      <MainTabBarView />
    </div>
  );
}
