'use client';

import { useRequest } from '@/shared/hooks/useRequest';
import { logout } from '../api/auth.api';

export function useLogout(): { onLogout: () => void; isPending: boolean } {
  const { run, isPending } = useRequest();

  return { onLogout: () => void run(logout), isPending };
}
