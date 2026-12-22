import Link from 'next/link';
import { LogoutButtonView } from './LogoutButton.view';

// Temporary header of the logged-in pages (H10, Q10): the brand, the menu 홈·설정 only, the member and the logout.
// The common navigation (with 통계) is made in a later topic.
export function MainHeaderView({ email }: { email: string }) {
  return (
    <header className="flex h-12 items-center justify-between border-b bg-background px-4 text-sm">
      <div className="flex items-center gap-4">
        <Link href="/" className="font-bold text-primary">
          CashNest
        </Link>
        <nav aria-label="주 메뉴" className="flex items-center gap-3">
          <Link href="/" className="font-semibold text-primary">
            홈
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
