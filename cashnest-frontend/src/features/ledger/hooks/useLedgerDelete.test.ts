import { act, renderHook } from '@testing-library/react';
import { AxiosError, type AxiosResponse } from 'axios';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { notify } from '@/shared/lib/notify';
import { deleteLedger } from '../api/ledger.api';
import { useLedgerDelete } from './useLedgerDelete';

const refresh = vi.fn();

vi.mock('next/navigation', () => ({ useRouter: () => ({ refresh }) }));
vi.mock('../api/ledger.api', () => ({ createLedger: vi.fn(), updateLedger: vi.fn(), deleteLedger: vi.fn() }));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));
vi.mock('@/shared/lib/notify', () => ({ notify: vi.fn() }));

function failure(status: number, data: object) {
  return new AxiosError('failed', 'ERR_BAD_REQUEST', undefined, undefined, { status, data } as AxiosResponse);
}

describe('useLedgerDelete (F4)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('deletes, refreshes and closes', async () => {
    vi.mocked(deleteLedger).mockResolvedValue();
    const onClose = vi.fn();
    const { result } = renderHook(() => useLedgerDelete(10, onClose));

    await act(async () => result.current.onDelete());

    expect(deleteLedger).toHaveBeenCalledWith(10);
    expect(refresh).toHaveBeenCalledTimes(1);
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('notifies the message, refreshes and closes on 404 LEDGER_NOT_FOUND', async () => {
    vi.mocked(deleteLedger).mockRejectedValue(
      failure(404, { code: 'LEDGER_NOT_FOUND', message: '거래를 찾을 수 없습니다.', details: [] }),
    );
    const onClose = vi.fn();
    const { result } = renderHook(() => useLedgerDelete(10, onClose));

    await act(async () => result.current.onDelete());

    expect(notify).toHaveBeenCalledWith('거래를 찾을 수 없습니다.');
    expect(refresh).toHaveBeenCalledTimes(1);
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('hands other errors to the common handler and stays open', async () => {
    const error = failure(500, { code: 'INTERNAL_ERROR', message: 'x', details: [] });
    vi.mocked(deleteLedger).mockRejectedValue(error);
    const onClose = vi.fn();
    const { result } = renderHook(() => useLedgerDelete(10, onClose));

    await act(async () => result.current.onDelete());

    expect(handleRequestError).toHaveBeenCalledWith(error);
    expect(onClose).not.toHaveBeenCalled();
    expect(refresh).not.toHaveBeenCalled();
  });
});
