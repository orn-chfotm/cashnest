import Link from 'next/link';
import { fetchMe } from '@/features/user/api/user.server.api';
import { LogoutButtonView } from '@/features/user/components/LogoutButton.view';

export default async function HomePage() {
  const result = await fetchMe();
  if (!result.ok) {
    throw new Error(`fetchMe failed: ${result.status}`);
  }

  return (
    <main className="flex min-h-screen flex-col">
      <header className="flex h-12 items-center justify-between border-b px-4 text-sm">
        <b className="text-primary">CashNest</b>
        <div className="flex items-center gap-3">
          <Link href="/settings" className="font-bold text-primary">
            설정
          </Link>
          <span>{result.data.email}</span>
          <LogoutButtonView />
        </div>
      </header>
    </main>
  );
}
