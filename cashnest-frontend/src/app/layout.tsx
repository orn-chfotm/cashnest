import type { Metadata } from 'next';
import { ProgressBarContainer } from '@/shared/progress/ProgressBarContainer';
import './globals.css';

export const metadata: Metadata = {
  title: 'CashNest',
};

export default function RootLayout({ children }: LayoutProps<'/'>) {
  return (
    <html lang="ko">
      <body>
        <ProgressBarContainer />
        {children}
      </body>
    </html>
  );
}
