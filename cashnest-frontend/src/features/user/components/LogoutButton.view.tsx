'use client';

import { Button } from '@/shared/ui/button';
import { useLogout } from '../hooks/useLogout';

export function LogoutButtonView() {
  const { onLogout, isPending } = useLogout();

  return (
    <Button type="button" variant="outline" size="sm" disabled={isPending} onClick={onLogout}>
      로그아웃
    </Button>
  );
}
