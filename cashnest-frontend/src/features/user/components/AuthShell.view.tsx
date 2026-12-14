import Link from 'next/link';
import type { ReactNode } from 'react';
import { cn } from '@/shared/lib/utils';

interface AuthShellViewProps {
  active: 'login' | 'signup';
  tagline: string;
  children: ReactNode;
}

const TAB = 'flex-1 rounded-md py-1.5 text-center text-sm';
const TAB_ACTIVE = 'bg-background font-bold text-primary shadow-sm';

export function AuthShellView({ active, tagline, children }: AuthShellViewProps) {
  return (
    <main className="flex min-h-screen flex-col md:flex-row">
      <aside className="flex flex-col justify-between bg-gradient-to-br from-brand-from to-brand-to p-4 text-white md:w-2/5 md:p-10">
        <b className="text-base md:text-xl">CashNest</b>
        <div className="hidden md:block">
          <div className="flex h-14 items-end gap-1" aria-hidden="true">
            <i className="h-[40%] flex-1 rounded-sm bg-blue-300/45" />
            <i className="h-[70%] flex-1 rounded-sm bg-blue-300/45" />
            <i className="h-[55%] flex-1 rounded-sm bg-blue-300/45" />
            <i className="h-full flex-1 rounded-sm bg-blue-300/90" />
          </div>
          <p className="mt-3 text-sm text-blue-100">{tagline}</p>
        </div>
      </aside>
      <section className="flex flex-1 items-center justify-center p-4 md:p-10">
        <div className="w-full max-w-sm">
          <div className="mb-4 flex rounded-lg bg-secondary p-1 text-muted-foreground">
            {active === 'login' ? (
              <span className={cn(TAB, TAB_ACTIVE)}>로그인</span>
            ) : (
              <Link href="/login" className={TAB}>
                로그인
              </Link>
            )}
            {active === 'signup' ? (
              <span className={cn(TAB, TAB_ACTIVE)}>회원가입</span>
            ) : (
              <Link href="/signup" className={TAB}>
                회원가입
              </Link>
            )}
          </div>
          {children}
        </div>
      </section>
    </main>
  );
}
