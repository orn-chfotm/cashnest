import Link from 'next/link';

/** 후보를 보일 수 없을 때(이미 저장함, 만료, 처리 중 등)의 안내와 목록으로 가는 길. */
export function UploadReviewUnavailableView({ message }: { message: string }) {
  return (
    <div role="alert" className="space-y-3 p-8 text-center">
      <p>{message}</p>
      <Link href="/uploads" className="font-bold text-primary underline">
        업로드 목록으로
      </Link>
    </div>
  );
}
