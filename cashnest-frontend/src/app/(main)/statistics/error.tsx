'use client';

import { Button } from '@/shared/ui/button';

export default function ErrorPage({ retry }: { error: unknown; retry: () => void }) {
  return (
    <div role="alert" className="space-y-3 p-4 text-sm">
      <p>화면을 불러오지 못했습니다.</p>
      <Button variant="outline" onClick={() => retry()}>
        다시 시도
      </Button>
    </div>
  );
}
