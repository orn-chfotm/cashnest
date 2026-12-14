'use client';

import { useRequest } from '@/shared/hooks/useRequest';
import { Button } from '@/shared/ui/button';
import { logout } from '../api/auth.api';

export function LogoutButtonView() {
  const { run, isPending } = useRequest();

  return (
    <Button type="button" variant="outline" size="sm" disabled={isPending} onClick={() => run(logout)}>
      로그아웃
    </Button>
  );
}
