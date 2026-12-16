import { ChevronRight } from 'lucide-react';
import Link from 'next/link';
import { CategoryIconView } from '@/features/category/components/CategoryIcon.view';

const ITEMS = [
  {
    href: '/settings/categories/income',
    title: '수입 카테고리 관리',
    description: '수입 항목의 이름·색·아이콘을 바꿉니다',
    color: '#3B82F6',
    icon: 'WALLET',
  },
  {
    href: '/settings/categories/expense',
    title: '지출 카테고리 관리',
    description: '지출 항목의 이름·색·아이콘을 바꿉니다',
    color: '#F97316',
    icon: 'RECEIPT',
  },
] as const;

export default function SettingsPage() {
  return (
    <div className="mx-auto w-full max-w-3xl px-4 py-4">
      <h1 className="text-xl font-bold">설정</h1>
      <h2 className="mt-3 mb-1 text-xs font-bold tracking-wide text-muted-foreground">카테고리</h2>
      <ul className="overflow-hidden rounded-lg border bg-card">
        {ITEMS.map((item) => (
          <li key={item.href} className="border-b last:border-b-0">
            <Link href={item.href} className="flex items-center gap-3 px-3.5 py-3 hover:bg-muted">
              <CategoryIconView color={item.color} icon={item.icon} className="size-9 rounded-lg" />
              <span className="flex-1">
                <b className="block text-sm">{item.title}</b>
                <small className="text-xs text-muted-foreground">{item.description}</small>
              </span>
              <ChevronRight className="size-4 text-muted-foreground" aria-hidden="true" />
            </Link>
          </li>
        ))}
      </ul>
    </div>
  );
}
