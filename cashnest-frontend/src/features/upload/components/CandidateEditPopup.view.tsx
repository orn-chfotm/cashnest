'use client';

import type { ReactNode } from 'react';
import { cn } from '@/shared/lib/utils';
import { Button } from '@/shared/ui/button';
import { Dialog, DialogContent, DialogTitle } from '@/shared/ui/dialog';
import { FieldErrorView } from '@/shared/ui/FieldError.view';
import { Input } from '@/shared/ui/input';
import type { CandidateReview } from '../hooks/useCandidateReview';
import { buildCompare, formatCount, NO_TYPE_LABEL, TYPE_LABEL } from '../lib/candidateFormat';
import { assignCategory, changeType } from '../lib/candidateRows';
import { DUPLICATE_UNCHECKED_MESSAGE } from '../lib/uploadMessages';
import type { CandidateField, UploadCategoryOption, UploadLedgerType } from '../types/upload.types';
import { CandidateBadgeView } from './CandidateBadge.view';
import { CandidateCategoryTilesView } from './CandidateCategoryTiles.view';
import { CandidateCompareTableView } from './CandidateCompareTable.view';

const TYPES: UploadLedgerType[] = ['EXPENSE', 'INCOME'];

function Field({ label, error, children }: { label: string; error?: string; children: ReactNode }) {
  return (
    <div>
      <label className="grid gap-1 text-xs font-bold">
        {label}
        {children}
      </label>
      <FieldErrorView message={error} />
    </div>
  );
}

type Popup = NonNullable<CandidateReview['popup']>;

function PopupBody({
  popup,
  review,
  categories,
}: {
  popup: Popup;
  review: CandidateReview;
  categories: UploadCategoryOption[];
}) {
  const { item, original } = popup;
  const { row, errors, category } = item;
  const { values, duplicate, excluded } = row;
  const errorOf = (field: CandidateField) => errors.find((error) => error.field === field)?.reason;
  const inputClass = (field: CandidateField) => cn('h-9 font-normal', errorOf(field) && 'border-2 border-red-700');
  const change = (patch: Partial<typeof values>) => review.setDraft({ ...values, ...patch });
  const pickCategory = (picked: UploadCategoryOption) => review.setDraft(assignCategory(row, picked).values);
  const typesToShow = values.type ? [values.type] : TYPES;
  const aiPicked = row.recommended && values.categoryId !== '' && values.categoryId === row.original.categoryId;

  return (
    <>
      <div className="grid flex-1 content-start gap-3 overflow-y-auto px-4 py-3.5">
        {(errors.length > 0 || original.errors.length > 0) && (
          <div className="rounded-lg border border-red-700 bg-red-50 px-2.5 py-2 text-red-700">
            <b>! 오류</b>{' '}
            {errors.length > 0
              ? errors.map((error) => error.reason).join(', ')
              : '고쳤습니다. 적용을 누르면 저장에 들어갑니다.'}
          </div>
        )}
        {item.typeMissing && (
          <div className="rounded-lg border border-orange-600 bg-orange-50 px-2.5 py-2 text-orange-900">
            <b>{NO_TYPE_LABEL}</b> 지출인지 수입인지 골라주세요.
          </div>
        )}
        {duplicate?.status === 'SUSPECTED' && (
          <div className="rounded-lg border border-dashed border-amber-600 bg-amber-50 px-2.5 py-2">
            <b className="text-amber-800">= 중복 의심</b>
            {duplicate.reason && <span> 이유: {duplicate.reason}</span>}
            {duplicate.reason && duplicate.matches.length > 1 && (
              <span className="block text-xs text-muted-foreground">첫 번째 거래에 대한 이유입니다.</span>
            )}
          </div>
        )}
        {duplicate?.status === 'UNCHECKED' && (
          <div className="rounded-lg border border-dotted border-slate-500 bg-slate-100 px-2.5 py-2">
            <b>? 확인 못함</b> {DUPLICATE_UNCHECKED_MESSAGE}
          </div>
        )}
        {duplicate && <CandidateCompareTableView compare={buildCompare(values, category?.name ?? null, duplicate)} />}

        <div className="grid grid-cols-2 items-end gap-2.5">
          <div>
            <div role="group" aria-label="유형" className="grid h-9 grid-cols-2 rounded-[10px] bg-slate-100 p-[3px]">
              {TYPES.map((type) => (
                <button
                  key={type}
                  type="button"
                  aria-pressed={values.type === type}
                  onClick={() => review.setDraft(changeType(row, type).values)}
                  className={cn(
                    'rounded-lg font-bold text-muted-foreground',
                    values.type === type && (type === 'EXPENSE' ? 'bg-red-700 text-white' : 'bg-green-700 text-white'),
                  )}
                >
                  {TYPE_LABEL[type]}
                </button>
              ))}
            </div>
            <FieldErrorView message={errorOf('type')} />
          </div>
          <Field label="금액" error={errorOf('amount')}>
            <Input
              inputMode="numeric"
              value={values.amount}
              onChange={(event) => change({ amount: event.target.value.replace(/,/g, '') })}
              className={inputClass('amount')}
            />
          </Field>
        </div>

        <div className="grid gap-2">
          <p className="flex items-center gap-1.5 text-xs font-bold">
            카테고리
            {aiPicked && <CandidateBadgeView tone="ai">AI 추천</CandidateBadgeView>}
            {item.categoryMissing && <CandidateBadgeView tone="missing">골라주세요</CandidateBadgeView>}
          </p>
          {typesToShow.map((type) => (
            <CandidateCategoryTilesView
              key={type}
              label={`${TYPE_LABEL[type]} 카테고리`}
              categories={categories.filter((option) => option.type === type)}
              selectedId={values.categoryId}
              onSelect={pickCategory}
            />
          ))}
          <FieldErrorView message={errorOf('categoryId')} />
        </div>

        <div className="grid grid-cols-2 items-start gap-2.5">
          <Field label="거래일" error={errorOf('ledgerDate')}>
            <Input
              type="date"
              value={values.ledgerDate}
              onChange={(event) => change({ ledgerDate: event.target.value })}
              className={inputClass('ledgerDate')}
            />
          </Field>
          <Field label="결제수단 (선택)" error={errorOf('paymentMethod')}>
            <Input
              value={values.paymentMethod}
              onChange={(event) => change({ paymentMethod: event.target.value })}
              className={inputClass('paymentMethod')}
            />
          </Field>
        </div>
        <Field label="메모 (선택)" error={errorOf('memo')}>
          <Input value={values.memo} onChange={(event) => change({ memo: event.target.value })} className={inputClass('memo')} />
        </Field>
      </div>

      <div className="flex gap-2 border-t px-4 py-3">
        <Button
          type="button"
          variant="outline"
          className="h-11 flex-1 border-red-200 bg-red-50 text-red-700"
          onClick={() => review.actOnPopup(excluded ? 'include' : 'exclude')}
        >
          {excluded ? '다시 넣기' : duplicate ? '중복이에요 · 빼기' : '저장에서 빼기'}
        </Button>
        <Button type="button" className="h-11 flex-[2]" onClick={() => review.actOnPopup('apply')}>
          {duplicate ? '다른 거래예요 · 넣기' : '적용'}
        </Button>
      </div>
    </>
  );
}

/** 수정 팝업. 데스크톱은 오른쪽, 640px 미만은 아래에 뜬다. 닫으면 고치던 값을 버린다. */
export function CandidateEditPopupView({
  review,
  categories,
}: {
  review: CandidateReview;
  categories: UploadCategoryOption[];
}) {
  const { popup } = review;

  return (
    <Dialog open={popup !== null} onOpenChange={(open) => !open && review.closePopup()}>
      {popup && (
        <DialogContent className="flex h-[92vh] max-h-[92vh] flex-col overflow-hidden p-0 sm:top-0 sm:right-0 sm:bottom-0 sm:left-auto sm:h-full sm:max-h-full sm:w-[35rem] sm:max-w-full sm:translate-x-0 sm:translate-y-0 sm:rounded-none">
          <div className="flex items-center justify-between gap-2 border-b px-4 py-3">
            <Button type="button" variant="outline" disabled={popup.position <= 0} onClick={() => review.movePopup(-1)}>
              ‹ 이전
            </Button>
            <div className="text-center">
              <DialogTitle className="font-bold">거래 후보 수정</DialogTitle>
              {popup.position >= 0 && (
                <p className="text-xs text-muted-foreground">
                  {formatCount(popup.position + 1)} / {formatCount(popup.total)}
                </p>
              )}
            </div>
            <div className="flex gap-1.5">
              <Button
                type="button"
                variant="outline"
                disabled={popup.position < 0 || popup.position >= popup.total - 1}
                onClick={() => review.movePopup(1)}
              >
                다음 ›
              </Button>
              <Button type="button" variant="outline" aria-label="닫기" onClick={review.closePopup}>
                ✕
              </Button>
            </div>
          </div>
          <PopupBody popup={popup} review={review} categories={categories} />
        </DialogContent>
      )}
    </Dialog>
  );
}
