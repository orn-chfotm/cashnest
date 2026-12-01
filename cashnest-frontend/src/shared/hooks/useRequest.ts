'use client';

import { useRef, useState } from 'react';
import { handleRequestError } from '@/shared/api/handleRequestError';

export function useRequest() {
  const [isPending, setIsPending] = useState(false);
  const running = useRef(false);

  const run = async (
    task: () => Promise<void>,
    onError: (error: unknown) => void = handleRequestError,
  ) => {
    if (running.current) {
      return;
    }
    running.current = true;
    setIsPending(true);
    try {
      await task();
    } catch (error) {
      onError(error);
    } finally {
      running.current = false;
      setIsPending(false);
    }
  };

  return { run, isPending };
}
