'use client';

import { validateLedgerForm } from '@/features/ledger/schemas/ledgerForm.schema';
import { UploadReviewView, type UploadReviewProps } from '@/features/upload/components/UploadReview.view';
import type { CandidateValidator } from '@/features/upload/lib/candidateRows';

// 거래 입력 폼의 검증 함수를 그대로 쓴다. 후보에는 태그가 없다
const validate: CandidateValidator = (values) => validateLedgerForm({ ...values, tags: [] });

/**
 * 거래 도메인의 검증 함수를 업로드 화면에 잇는다. Server Component는 함수를 넘길 수 없고
 * 도메인끼리는 import하지 않으므로 `app/`의 Client Component에서 조립한다.
 */
export function UploadReviewAssemblyView(props: Omit<UploadReviewProps, 'validate'>) {
  return <UploadReviewView {...props} validate={validate} />;
}
