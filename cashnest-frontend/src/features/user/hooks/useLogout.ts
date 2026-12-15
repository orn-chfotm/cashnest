'use client';

export function useLogout(): { onLogout: () => void; isPending: boolean } {
  return { onLogout: () => {}, isPending: false };
}
