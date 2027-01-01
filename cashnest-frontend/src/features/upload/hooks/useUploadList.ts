'use client';

import type { AiUsage, Upload } from '../types/upload.types';

export function useUploadList(initialUploads: Upload[], initialUsages: AiUsage[]) {
  return {
    uploads: initialUploads,
    usage: initialUsages.find((item) => item.feature === 'UPLOAD_SCAN'),
    isPending: false,
    onCancel: (id: number) => void id,
    onDiscard: (id: number) => void id,
  };
}
