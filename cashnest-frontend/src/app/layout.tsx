import type { Metadata } from 'next';
import { GlobalProgressBarView } from '@/shared/progress/GlobalProgressBar.view';
import './globals.css';

export const metadata: Metadata = {
  title: 'CashNest',
};

export default function RootLayout({ children }: LayoutProps<'/'>) {
  return (
    <html lang="ko">
      <body>
        <GlobalProgressBarView />
        {children}
      </body>
    </html>
  );
}
