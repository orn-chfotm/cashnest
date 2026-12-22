'use client';

import { Button } from '@/shared/ui/button';

// Server query failures (5xx, unexpected errors) of the logged-in pages. The header of the layout stays.
export default function MainErrorPage({ retry }: { error: unknown; retry: () => void }) {
  return (
    <div role="alert" className="flex flex-col items-center gap-3 p-8 text-sm">
      <p>화면을 불러오지 못했습니다.</p>
      <Button variant="outline" onClick={() => retry()}>
        다시 시도
      </Button>
    </div>
  );
}
