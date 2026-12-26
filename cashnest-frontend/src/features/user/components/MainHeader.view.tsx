import Link from 'next/link';
import { LogoutButtonView } from './LogoutButton.view';
import { MainNavView } from './MainNav.view';

// 로그인 후 공통 헤더. 데스크톱(52px)은 브랜드·알약 메뉴·이메일·로그아웃,
// 모바일(48px)은 브랜드·로그아웃만(메뉴는 하단 탭바).
export function MainHeaderView({ email }: { email: string }) {
  return (
    <header className="flex h-12 items-center justify-between border-b bg-background px-3.5 text-sm sm:h-[52px] sm:px-6">
      <Link href="/calendar" className="text-[17px] font-bold text-primary">
        CashNest
      </Link>
      <MainNavView />
      <div className="flex items-center gap-3">
        <span className="hidden text-[12.5px] text-muted-foreground sm:inline">{email}</span>
        <LogoutButtonView />
      </div>
    </header>
  );
}
