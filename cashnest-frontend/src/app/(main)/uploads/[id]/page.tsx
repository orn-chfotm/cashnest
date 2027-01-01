import { notFound } from 'next/navigation';
import { getCategories } from '@/features/category/api/category.server.api';
import { getUploadDetail } from '@/features/upload/api/upload.server.api';
import { UploadReviewUnavailableView } from '@/features/upload/components/UploadReviewUnavailable.view';
import { HttpStatus } from '@/shared/api/httpStatus';
import { UploadReviewAssemblyView } from './UploadReviewAssembly.view';

export default async function UploadReviewPage({ params }: { params: Promise<{ id: string }> }) {
  const id = Number((await params).id);
  if (!Number.isSafeInteger(id) || id <= 0) {
    notFound();
  }
  const [detail, categories] = await Promise.all([getUploadDetail(id), getCategories()]);

  if (!detail.ok && detail.status === HttpStatus.NOT_FOUND) {
    notFound();
  }
  if (!detail.ok) {
    return <UploadReviewUnavailableView message={detail.error.message} />;
  }
  if (!categories.ok) {
    return <p role="alert" className="p-4">{categories.error.message}</p>;
  }

  return (
    <UploadReviewAssemblyView
      key={id}
      upload={detail.data.upload}
      candidates={detail.data.candidates}
      categories={categories.data}
    />
  );
}
