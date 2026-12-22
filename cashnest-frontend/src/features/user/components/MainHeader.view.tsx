import Link from 'next/link';
import { LogoutButtonView } from './LogoutButton.view';

// 로그인 후 화면의 임시 헤더(H10, Q10): 브랜드, 메뉴(캘린더·설정만), 회원, 로그아웃.
// The common navigation (with 통계) is made in a later topic.
export function MainHeaderView({ email }: { email: string }) {
  return (
    <header className="flex h-12 items-center justify-between border-b bg-background px-4 text-sm">
      <div className="flex items-center gap-4">
        <Link href="/calendar" className="font-bold text-primary">
          CashNest
        </Link>
        <nav aria-label="주 메뉴" className="flex items-center gap-3">
          <Link href="/calendar" className="font-semibold text-primary">
            캘린더
          </Link>
          <Link href="/settings" className="font-semibold text-primary">
            설정
          </Link>
        </nav>
      </div>
      <div className="flex items-center gap-3">
        <span>{email}</span>
        <LogoutButtonView />
      </div>
    </header>
  );
}
