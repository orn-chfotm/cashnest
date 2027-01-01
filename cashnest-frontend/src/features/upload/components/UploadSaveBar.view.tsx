import { Button } from '@/shared/ui/button';
import { formatCount } from '../lib/candidateFormat';
import type { CandidateCounts } from '../lib/candidateRows';

interface UploadSaveBarProps {
  counts: CandidateCounts;
  isSaving: boolean;
  disabled: boolean;
  onSave: () => void;
}

/** 저장할 건수, 빠지는 건수와 내역, 저장 단추. */
export function UploadSaveBarView({ counts, isSaving, disabled, onSave }: UploadSaveBarProps) {
  const breakdown = [
    ['직접 뺀', counts.excluded],
    ['오류', counts.error],
    ['유형 없음', counts.typeMissing],
    ['카테고리 없음', counts.categoryMissing],
  ] as const;

  return (
    <footer className="sticky bottom-[60px] z-20 flex min-h-14 items-center justify-between gap-2.5 border-t bg-background px-3 py-2 sm:bottom-0 sm:px-6">
      <span>
        <b>저장 {formatCount(counts.save)}건</b> · 빠지는 {formatCount(counts.left)}건{' '}
        {counts.left > 0 && (
          <span className="text-xs text-muted-foreground">
            (
            {breakdown
              .filter(([, count]) => count > 0)
              .map(([label, count]) => `${label} ${formatCount(count)}`)
              .join(' · ')}
            )
          </span>
        )}
      </span>
      <Button type="button" className="h-[38px] px-7" disabled={disabled || isSaving || counts.save === 0} onClick={onSave}>
        {formatCount(counts.save)}건 저장{isSaving && ' 중…'}
      </Button>
    </footer>
  );
}
