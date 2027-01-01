'use client';

import { DownloadIcon } from 'lucide-react';
import { useRef, type ChangeEvent, type DragEvent } from 'react';
import { Button } from '@/shared/ui/button';
import type { AiUsage } from '../types/upload.types';

interface UploadPickerProps {
  usage?: AiUsage; // UPLOAD_SCAN의 사용량
  error: string | null;
  isSending: boolean;
  isDownloading: boolean;
  onSelectFiles: (files: File[]) => void;
  onDownloadTemplate: () => void;
}

// 파일 올리기: 남은 횟수, 파일 선택(끌어 놓기), 접수 오류, 받는 형식, 템플릿, AI 전송 안내
export function UploadPickerView(props: UploadPickerProps) {
  const { usage, error, isSending, isDownloading, onSelectFiles, onDownloadTemplate } = props;
  const input = useRef<HTMLInputElement>(null);

  const onChange = (event: ChangeEvent<HTMLInputElement>) => {
    onSelectFiles(Array.from(event.target.files ?? []));
    event.target.value = ''; // 같은 파일을 다시 고를 수 있게 한다
  };

  const onDrop = (event: DragEvent<HTMLDivElement>) => {
    event.preventDefault();
    onSelectFiles(Array.from(event.dataTransfer.files));
  };

  return (
    <section aria-labelledby="upload-picker-title" className="rounded-xl border bg-card p-3.5">
      <div className="flex items-baseline justify-between gap-2">
        <h2 id="upload-picker-title" className="text-sm font-bold">
          파일 올리기
        </h2>
        {usage && (
          <p className="text-xs text-muted-foreground">
            오늘 남은 횟수 <b className="text-foreground">{`${usage.remaining} / ${usage.limit}`}</b>
          </p>
        )}
      </div>

      <div
        data-testid="upload-drop"
        onDragOver={(event) => event.preventDefault()}
        onDrop={onDrop}
        className="my-2.5 flex flex-col items-center gap-1.5 sm:rounded-lg sm:border-2 sm:border-dashed sm:border-slate-400 sm:p-5"
      >
        <p className="hidden text-sm sm:block">파일을 끌어 놓거나</p>
        <Button className="h-10 w-full sm:h-8 sm:w-auto" disabled={isSending} onClick={() => input.current?.click()}>
          파일 선택
        </Button>
        {/* accept를 두지 않는다. HEIC 같은 파일도 골라야 바꿔 올리라는 안내를 받는다 */}
        <input ref={input} type="file" aria-label="올릴 파일" className="hidden" disabled={isSending} onChange={onChange} />
      </div>

      {isSending && (
        <p role="status" className="mb-2 text-sm">
          파일을 보내는 중입니다…
        </p>
      )}
      {error && (
        <p role="alert" className="mb-2 rounded-lg border border-red-200 bg-red-50 px-2.5 py-2 text-sm text-red-700">
          {error}
        </p>
      )}

      <ul className="list-inside list-disc text-xs text-muted-foreground">
        <li>영수증 사진 jpg·png 10MB</li>
        <li>엑셀 xlsx·csv 5MB, 1,000행</li>
        <li>글 txt 40줄, 4,000자</li>
        <li>한 번에 파일 1개</li>
      </ul>
      <Button variant="outline" size="sm" className="my-2" disabled={isDownloading} onClick={onDownloadTemplate}>
        <DownloadIcon />
        템플릿 내려받기
      </Button>
      <p className="rounded-lg border border-amber-200 bg-amber-50 px-3 py-1.5 text-xs">
        올린 파일의 내용(가게 이름, 메모 등)은 AI로 보내질 수 있습니다. 원본 파일은 저장하지 않습니다.
      </p>
    </section>
  );
}
