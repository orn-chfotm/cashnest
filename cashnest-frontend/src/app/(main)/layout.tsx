import type { ReactNode } from 'react';
import { fetchMe } from '@/features/user/api/user.server.api';
import { MainHeaderView } from '@/features/user/components/MainHeader.view';

// 임시 헤더(메뉴는 캘린더·설정만). 공통 내비게이션은 이후 주제에서 만든다.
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
