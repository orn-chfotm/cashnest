import Link from 'next/link';
import type { ReactNode } from 'react';
import { fetchMe } from '@/features/user/api/user.server.api';
import { LogoutButtonView } from '@/features/user/components/LogoutButton.view';

// Temporary header (same level as the home page). The common navigation is made in a later topic.
export default async function MainLayout({ children }: { children: ReactNode }) {
  const result = await fetchMe();
  if (!result.ok) {
    throw new Error(`fetchMe failed: ${result.status}`);
  }

  return (
    <div className="flex min-h-screen flex-col">
      <header className="flex h-12 items-center justify-between border-b px-4 text-sm">
        <Link href="/" className="font-bold text-primary">
          CashNest
        </Link>
        <div className="flex items-center gap-3">
          <Link href="/settings" className="font-bold text-primary">
            설정
          </Link>
          <span>{result.data.email}</span>
          <LogoutButtonView />
        </div>
      </header>
      <main className="flex-1 bg-muted/30">{children}</main>
    </div>
  );
}
