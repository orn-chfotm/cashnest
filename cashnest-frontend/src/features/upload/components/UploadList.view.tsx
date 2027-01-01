'use client';

import type { AiUsage, Upload } from '../types/upload.types';

export interface UploadListProps {
  uploads: Upload[]; // 서버가 조회한 첫 목록
  usages: AiUsage[]; // 서버가 조회한 첫 사용량
}

export function UploadListView(props: UploadListProps) {
  return <div data-count={props.uploads.length} />;
}
