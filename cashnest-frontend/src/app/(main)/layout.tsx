import type { ReactNode } from 'react';
import { fetchMe } from '@/features/user/api/user.server.api';
import { MainHeaderView } from '@/features/user/components/MainHeader.view';

// Temporary header (menu 홈·설정 only). The common navigation is made in a later topic.
export default async function MainLayout({ children }: { children: ReactNode }) {
  const result = await fetchMe();
  if (!result.ok) {
    throw new Error(`fetchMe failed: ${result.status}`);
  }

  return (
    <div className="flex min-h-screen flex-col">
      <MainHeaderView email={result.data.email} />
      <main className="flex-1 bg-muted/30">{children}</main>
    </div>
  );
}
