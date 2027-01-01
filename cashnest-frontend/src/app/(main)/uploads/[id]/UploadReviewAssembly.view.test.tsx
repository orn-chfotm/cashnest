import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { UploadReviewAssemblyView } from './UploadReviewAssembly.view';

vi.mock('next/navigation', () => ({ useRouter: () => ({ push: vi.fn(), refresh: vi.fn() }) }));

const base = {
  type: 'EXPENSE',
  categoryId: 1,
  categoryRecommended: false,
  memo: null,
  paymentMethod: null,
  errors: [],
  duplicate: null,
} as const;

afterEach(cleanup);

describe('UploadReviewAssemblyView', () => {
  it('judges rows with the same validation as the ledger form', () => {
    render(
      <UploadReviewAssemblyView
        upload={{
          id: 5,
          fileName: 'a.csv',
          sourceType: 'SPREADSHEET',
          status: 'READY',
          failureCode: null,
          candidateCount: 3,
          errorCount: 0,
          duplicateCount: 0,
          duplicateCheck: 'DONE',
          createdAt: '2026-12-29T03:00:00Z',
          finishedAt: '2026-12-29T03:04:10Z',
          expiresAt: '2027-01-05T03:04:10Z',
        }}
        categories={[{ id: 1, type: 'EXPENSE', name: '식비', color: '#F97316', icon: 'UTENSILS' }]}
        candidates={[
          { ...base, errors: [], rowNumber: 1, ledgerDate: '2026-12-01', amount: 10_000_000_000 },
          { ...base, errors: [], rowNumber: 2, ledgerDate: '2026-12-01', amount: 10_000_000_001 },
          { ...base, errors: [], rowNumber: 3, ledgerDate: '1999-12-31', amount: 100 },
        ]}
      />,
    );

    const footer = screen.getByRole('contentinfo');
    expect(footer.textContent).toContain('저장 1건');
    expect(footer.textContent).toContain('오류 2');
    expect(screen.getByRole('group', { name: '2행' }).textContent).toContain('금액은 100억 원 이하로 입력해주세요.');
    expect(screen.getByRole('group', { name: '3행' }).textContent).toContain('거래일은 2000-01-01부터');
  });
});
