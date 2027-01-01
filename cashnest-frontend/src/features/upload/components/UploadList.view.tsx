'use client';

import { ChevronLeftIcon } from 'lucide-react';
import Link from 'next/link';
import { AI_NOTICE_MESSAGE } from '@/shared/lib/aiNotice';
import { Button, buttonVariants } from '@/shared/ui/button';
import { useUploadFile } from '../hooks/useUploadFile';
import { useUploadList } from '../hooks/useUploadList';
import { useUploadTemplate } from '../hooks/useUploadTemplate';
import {
  formatExpiryDate,
  formatUploadedAt,
  isActiveUpload,
  needsAiNotice,
  UPLOAD_SOURCE_LABELS,
} from '../lib/uploadListFormat';
import type { AiUsage, Upload } from '../types/upload.types';
import { UploadPickerView } from './UploadPicker.view';
import { UploadStatusView } from './UploadStatus.view';

export interface UploadListProps {
  uploads: Upload[]; // 서버가 조회한 첫 목록
  usages: AiUsage[]; // 서버가 조회한 첫 사용량
}

const HEADINGS = ['파일 이름', '종류', '올린 시각', '상태', '보관 기한', '할 일'];
const CELL = 'px-2 py-1.5 align-middle max-sm:block max-sm:px-0 max-sm:py-0.5';

// 업로드 화면(/uploads): 왼쪽(휴대폰은 위) 파일 올리기, 오른쪽 목록. 640px 미만에서는 행이 카드가 된다
export function UploadListView({ uploads: initialUploads, usages }: UploadListProps) {
  const list = useUploadList(initialUploads, usages);
  const file = useUploadFile(list);
  const template = useUploadTemplate();

  const actions = (upload: Upload) => {
    if (isActiveUpload(upload)) {
      return (
        <Button variant="outline" size="sm" disabled={list.isPending} onClick={() => list.onCancel(upload.id)}>
          취소
        </Button>
      );
    }
    return (
      <>
        {upload.status === 'READY' && (
          <Link href={`/uploads/${upload.id}`} className={buttonVariants({ size: 'sm' })}>
            열기
          </Link>
        )}
        {upload.failureCode === 'COLUMNS_NOT_RECOGNIZED' && (
          <Button variant="outline" size="sm" disabled={template.isDownloading} onClick={template.onDownload}>
            템플릿
          </Button>
        )}
        <Button variant="outline" size="sm" disabled={list.isPending} onClick={() => list.onDiscard(upload.id)}>
          {upload.status === 'FAILED' ? '지우기' : '버리기'}
        </Button>
      </>
    );
  };

  return (
    <div className="pb-8">
      <div className="relative flex h-12 items-center justify-center border-b bg-background px-3">
        <Link
          href="/calendar"
          aria-label="캘린더로 돌아가기"
          className={buttonVariants({ variant: 'ghost', size: 'icon', className: 'absolute left-3' })}
        >
          <ChevronLeftIcon />
        </Link>
        <h1 className="text-base font-bold">가져오기</h1>
      </div>

      <div className="mx-auto flex max-w-7xl flex-col gap-4 px-3 py-3 sm:px-6 sm:py-4 xl:flex-row xl:items-start">
        <div className="xl:w-96 xl:shrink-0">
          <UploadPickerView
            usage={list.usage}
            error={file.error}
            isSending={file.isSending}
            isDownloading={template.isDownloading}
            onSelectFiles={file.onSelectFiles}
            onDownloadTemplate={template.onDownload}
          />
        </div>

        <div className="min-w-0 flex-1">
          {list.uploads.length === 0 ? (
            <div className="rounded-xl border bg-card p-6 text-center text-sm">
              <p>올린 파일이 없습니다.</p>
              <p className="text-xs text-muted-foreground">템플릿이나 영수증 사진을 올려 보세요.</p>
            </div>
          ) : (
            <>
              <table className="w-full border-collapse text-sm max-sm:block sm:border sm:bg-card">
                <thead className="max-sm:hidden">
                  <tr className="border-b bg-muted text-left text-xs text-muted-foreground">
                    {HEADINGS.map((heading) => (
                      <th key={heading} scope="col" className="px-2 py-1.5 font-semibold whitespace-nowrap">
                        {heading}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody className="max-sm:flex max-sm:flex-col max-sm:gap-2">
                  {list.uploads.map((upload) => (
                    <tr key={upload.id} className="border-b max-sm:block max-sm:rounded-xl max-sm:border max-sm:bg-card max-sm:p-3">
                      <td className={`${CELL} font-medium break-all`}>{upload.fileName}</td>
                      <td className={`${CELL} text-xs whitespace-nowrap max-sm:hidden`}>
                        {UPLOAD_SOURCE_LABELS[upload.sourceType]}
                      </td>
                      <td className={`${CELL} text-xs whitespace-nowrap max-sm:hidden`}>
                        {formatUploadedAt(upload.createdAt)}
                      </td>
                      <td className={CELL}>
                        <UploadStatusView upload={upload} />
                      </td>
                      <td className={`${CELL} text-xs whitespace-nowrap`}>
                        {upload.expiresAt ? (
                          <>
                            {formatExpiryDate(upload.expiresAt)}
                            <span className="sm:hidden">까지</span>
                          </>
                        ) : (
                          <span className="max-sm:hidden">-</span>
                        )}
                      </td>
                      <td className={CELL}>
                        <div className="flex gap-1.5 max-sm:justify-end">{actions(upload)}</div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              <p className="mt-1 text-xs text-muted-foreground">
                확인 대기 최대 10건 + 진행 중 1건. 상태는 저절로 바뀝니다.
              </p>
              {list.uploads.some(needsAiNotice) && (
                <p className="mt-1 text-xs text-muted-foreground">{AI_NOTICE_MESSAGE}</p>
              )}
            </>
          )}
        </div>
      </div>
    </div>
  );
}
