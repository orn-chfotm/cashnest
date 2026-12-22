'use client';

import { Button } from '@/shared/ui/button';

// 로그인 후 페이지의 서버 조회 실패(5xx, 예상하지 못한 오류). layout의 헤더는 그대로 남는다.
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
