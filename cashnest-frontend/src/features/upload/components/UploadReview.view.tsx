'use client';

import Link from 'next/link';
import { AI_NOTICE_MESSAGE } from '@/shared/lib/aiNotice';
import { cn } from '@/shared/lib/utils';
import { Button } from '@/shared/ui/button';
import { useCandidateLeaveGuard } from '../hooks/useCandidateLeaveGuard';
import { useCandidateReview, type CandidateReview } from '../hooks/useCandidateReview';
import { useCandidateSave, type CandidateSave } from '../hooks/useCandidateSave';
import { formatCount, formatSeoulMonthDay } from '../lib/candidateFormat';
import { CANDIDATE_FILTERS, type CandidateFilter } from '../lib/candidateList';
import { countCandidates, type CandidateValidator } from '../lib/candidateRows';
import { DUPLICATE_CHECK_FAILED_MESSAGE } from '../lib/uploadMessages';
import type { Candidate, Upload, UploadCategoryOption } from '../types/upload.types';
import { CandidateBadgeView } from './CandidateBadge.view';
import { CandidateBulkPanelView } from './CandidateBulkPanel.view';
import { CandidateEditPopupView } from './CandidateEditPopup.view';
import { CandidateTableView } from './CandidateTable.view';
import { UploadReviewUnavailableView } from './UploadReviewUnavailable.view';
import { UploadSaveBarView } from './UploadSaveBar.view';
import { UploadSaveDialogView } from './UploadSaveDialog.view';

export interface UploadReviewProps {
  upload: Upload;
  candidates: Candidate[];
  categories: UploadCategoryOption[];
  validate: CandidateValidator;
}

const LISTED_FAILURES = 5;
const linkButton = 'inline-flex min-h-8 items-center rounded-lg border bg-background px-3 text-sm font-semibold';

function SaveFailure({ save, review }: { save: CandidateSave; review: CandidateReview }) {
  if (!save.failure) return null;
  const failed = review.items.filter((item) =>
    item.row.saveErrors.some((error) => item.row.values[error.field] === error.value),
  );
  const go = (item: (typeof failed)[number]) => {
    review.changeFilter('all');
    review.openRow(item.row);
  };

  return (
    <div role="alert" className="mt-2 rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm">
      <b className="block text-red-700">
        저장하지 못했습니다.{save.failure.rejected && ' 한 건도 저장되지 않았습니다.'}
      </b>
      {save.failure.messages.map((message) => (
        <p key={message}>{message}</p>
      ))}
      {failed.slice(0, LISTED_FAILURES).map((item) => (
        <p key={item.row.rowNumber}>
          {item.row.saveErrors.map((error) => error.reason).join(', ')}{' '}
          <button type="button" className="font-bold underline" onClick={() => go(item)}>
            {item.row.rowNumber}행으로 이동
          </button>
        </p>
      ))}
      {failed.length > LISTED_FAILURES && <p>외 {formatCount(failed.length - LISTED_FAILURES)}행</p>}
      <p className="text-xs text-muted-foreground">고친 내용은 그대로 남아 있습니다.</p>
    </div>
  );
}

// 거르기 단추의 색은 목록의 표시와 맞춘다
const FILTER_TONE: Partial<Record<CandidateFilter, string>> = {
  error: 'border-red-700 text-red-700',
  suspected: 'border-dashed border-amber-600 bg-amber-50 text-amber-800',
  unchecked: 'border-dotted border-slate-500 bg-slate-100 text-slate-700',
  typeMissing: 'border-orange-600 bg-orange-50 text-orange-900',
  categoryMissing: 'border-orange-600 bg-orange-50 text-orange-900',
};

function ReviewHeader({ discard }: { discard: CandidateSave }) {
  return (
    <div className="grid h-12 grid-cols-[1fr_auto_1fr] items-center border-b bg-background px-3.5">
      <Link href="/uploads" className={cn(linkButton, 'justify-self-start')}>
        ‹ 업로드 목록
      </Link>
      <h1 className="text-base font-bold">후보 확인</h1>
      <Button
        type="button"
        variant="outline"
        className="justify-self-end border-red-200 bg-red-50 text-red-700"
        disabled={discard.isDiscarding || discard.isSaving || discard.finished}
        onClick={discard.openDiscard}
      >
        이 결과 버리기
      </Button>
    </div>
  );
}

export function UploadReviewView({ upload, candidates, categories, validate }: UploadReviewProps) {
  const review = useCandidateReview(candidates, categories, validate);
  const save = useCandidateSave(upload.id, review.items, review.addSaveErrors);
  const guard = useCandidateLeaveGuard(review.dirty && !save.finished && save.goneMessage === null);
  const counts = countCandidates(review.items);
  const showAiNotice = upload.sourceType !== 'TEMPLATE' || upload.duplicateCheck === 'DONE';

  if (save.goneMessage !== null) {
    return <UploadReviewUnavailableView message={save.goneMessage} />;
  }

  const expires = upload.expiresAt ? formatSeoulMonthDay(upload.expiresAt) : null;
  const info = [
    `후보 ${formatCount(candidates.length)}건`,
    upload.finishedAt && `${formatSeoulMonthDay(upload.finishedAt)} 처리`,
    expires && `${expires}까지 보관`,
  ]
    .filter(Boolean)
    .join(' · ');
  const showBulk = review.selectedItems.length > 0 && !review.popup;

  return (
    <div className="flex min-h-[calc(100dvh-48px-60px)] flex-col sm:min-h-[calc(100dvh-52px)]">
      <ReviewHeader discard={save} />
      <div className="flex flex-1">
        <div className={cn('min-w-0 flex-1 px-2.5 py-2.5 sm:px-6', showBulk && 'pb-[55vh] sm:pb-2.5')}>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p>
              <b className="text-base">{upload.fileName}</b> <span className="text-xs text-muted-foreground">{info}</span>
            </p>
            {showAiNotice && <CandidateBadgeView tone="ai">{AI_NOTICE_MESSAGE}</CandidateBadgeView>}
          </div>
          {upload.duplicateCheck === 'FAILED' && (
            <p className="mt-2 rounded-lg border border-amber-200 bg-amber-50 px-3 py-1.5 text-xs">
              {DUPLICATE_CHECK_FAILED_MESSAGE}
            </p>
          )}
          <SaveFailure save={save} review={review} />

          {candidates.length === 0 ? (
            <div className="mt-3 rounded-xl border bg-background p-8 text-center">
              <b>거래를 찾지 못했습니다</b>
              <div className="mt-3 flex justify-center gap-2">
                <Link href="/calendar" className={linkButton}>
                  직접 입력
                </Link>
                <Link href="/uploads" className={cn(linkButton, 'border-primary bg-primary text-primary-foreground')}>
                  다른 파일 올리기
                </Link>
              </div>
            </div>
          ) : (
            <>
              <div className="my-2 flex items-center gap-2 overflow-x-auto sm:flex-wrap">
                <div role="group" aria-label="보기" className="mr-2 flex shrink-0 rounded-[10px] bg-slate-200 p-[3px]">
                  {(['date', 'category'] as const).map((view) => (
                    <button
                      key={view}
                      type="button"
                      aria-pressed={review.view === view}
                      onClick={() => review.setView(view)}
                      className={cn(
                        'whitespace-nowrap rounded-lg px-4 py-1 font-bold text-muted-foreground',
                        review.view === view && 'bg-background text-primary shadow-sm',
                      )}
                    >
                      {view === 'date' ? '날짜순' : '카테고리별'}
                    </button>
                  ))}
                </div>
                {CANDIDATE_FILTERS.map(({ key, label, matches }) => (
                  <Button
                    key={key}
                    type="button"
                    variant={review.filter === key ? 'default' : 'outline'}
                    aria-pressed={review.filter === key}
                    className={cn('shrink-0', review.filter !== key && FILTER_TONE[key])}
                    onClick={() => review.changeFilter(key)}
                  >
                    {label} {formatCount(review.items.filter(matches).length)}
                  </Button>
                ))}
              </div>
              <CandidateTableView review={review} />
            </>
          )}
        </div>
        {showBulk && <CandidateBulkPanelView review={review} categories={categories} />}
      </div>

      {review.notice && (
        <div role="status" className="sticky bottom-32 z-30 mx-auto flex items-center gap-3 rounded-lg bg-slate-900 px-4 py-2 font-semibold text-white sm:bottom-16">
          {review.notice.message}
          {review.notice.undo && (
            <button type="button" className="font-bold underline" onClick={review.undoAssign}>
              되돌리기
            </button>
          )}
        </div>
      )}
      {candidates.length > 0 && (
        <UploadSaveBarView counts={counts} isSaving={save.isSaving} disabled={save.finished} onSave={save.openConfirm} />
      )}

      <CandidateEditPopupView review={review} categories={categories} />
      <UploadSaveDialogView
        open={save.confirming}
        title={`${formatCount(counts.save)}건을 저장할까요?`}
        description={
          counts.left > 0
            ? `빠지는 ${formatCount(counts.left)}건은 저장한 뒤에 다시 볼 수 없습니다.`
            : '모든 거래를 저장합니다.'
        }
        cancelLabel="더 확인하기"
        confirmLabel="저장"
        onCancel={save.closeConfirm}
        onConfirm={save.save}
      />
      <UploadSaveDialogView
        open={save.confirmingDiscard}
        title="이 결과를 버릴까요?"
        description="읽은 후보와 고친 내용이 사라지며 다시 볼 수 없습니다."
        cancelLabel="취소"
        confirmLabel="버리기"
        danger
        onCancel={save.closeDiscard}
        onConfirm={save.discard}
      />
      <UploadSaveDialogView
        open={guard.asking}
        title="고친 내용을 버리고 나갈까요?"
        description={`지금까지 고친 내용은 사라지고, 처음 읽은 후보는 ${expires ? `${expires}까지 ` : ''}남습니다.`}
        cancelLabel="계속 고치기"
        confirmLabel="나가기"
        danger
        onCancel={guard.stay}
        onConfirm={guard.leave}
      />
    </div>
  );
}
