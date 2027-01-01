import { UploadReviewUnavailableView } from '@/features/upload/components/UploadReviewUnavailable.view';

export default function NotFound() {
  return <UploadReviewUnavailableView message="이미 저장했거나 보관 기간이 지난 결과입니다." />;
}
