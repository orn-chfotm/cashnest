import { getAiUsages, getUploads } from '@/features/upload/api/upload.server.api';
import { UploadListView } from '@/features/upload/components/UploadList.view';

export default async function UploadsPage() {
  const [uploads, usages] = await Promise.all([getUploads(), getAiUsages()]);

  if (!uploads.ok) {
    return <p role="alert" className="p-4">{uploads.error.message}</p>;
  }
  if (!usages.ok) {
    return <p role="alert" className="p-4">{usages.error.message}</p>;
  }

  return <UploadListView uploads={uploads.data} usages={usages.data.items} />;
}
