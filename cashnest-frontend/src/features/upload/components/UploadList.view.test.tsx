import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { AxiosError, AxiosHeaders } from 'axios';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { DEFAULT_MESSAGE } from '@/shared/api/errors';
import { notify } from '@/shared/lib/notify';
import { AI_NOTICE_MESSAGE } from '@/shared/lib/aiNotice';
import {
  createUpload,
  downloadUploadTemplate,
  fetchAiUsages,
  fetchUploads,
} from '../api/upload.api';
import { UPLOAD_TEMPLATE_FILE_NAME } from '../lib/checkUploadFile';
import {
  DUPLICATE_CHECK_FAILED_MESSAGE,
  FILE_TOO_LARGE_MESSAGE,
  TEMPLATE_STILL_ALLOWED_MESSAGE,
  UNSUPPORTED_FILE_MESSAGE,
  UPLOAD_FAILURE_MESSAGES,
} from '../lib/uploadMessages';
import type { AiUsage, Upload } from '../types/upload.types';
import { UploadListView } from './UploadList.view';

vi.mock('../api/upload.api', () => ({
  cancelUpload: vi.fn(),
  createUpload: vi.fn(),
  discardUpload: vi.fn(),
  downloadUploadTemplate: vi.fn(),
  fetchAiUsages: vi.fn(),
  fetchUploads: vi.fn(),
}));
vi.mock('@/shared/lib/notify', () => ({ notify: vi.fn() }));

const upload = (values: Partial<Upload>): Upload => ({
  id: 1,
  fileName: 'card.csv',
  sourceType: 'SPREADSHEET',
  status: 'READY',
  failureCode: null,
  candidateCount: 42,
  errorCount: 2,
  duplicateCount: 3,
  duplicateCheck: 'DONE',
  createdAt: '2026-12-29T05:02:00Z',
  finishedAt: '2026-12-29T05:05:00Z',
  expiresAt: '2027-01-05T05:05:00Z',
  ...values,
});

const usages: AiUsage[] = [
  { feature: 'UPLOAD_SCAN', period: 'DAY', limit: 20, used: 3, remaining: 17, resetAt: '2026-12-29T15:00:00Z' },
];

const httpError = (status: number, code: string, message: string) =>
  new AxiosError('fail', undefined, undefined, undefined, {
    status,
    statusText: '',
    headers: {},
    config: { headers: new AxiosHeaders() },
    data: { code, message, details: [] },
  });

const setup = (uploads: Upload[] = []) => render(<UploadListView uploads={uploads} usages={usages} />);

const csv = (name = 'a.csv') => new File(['x'], name);

const select = (...files: File[]) =>
  act(async () => {
    fireEvent.change(screen.getByLabelText('올릴 파일'), { target: { files } });
  });

const rowOf = (fileName: string) => within(screen.getByText(fileName).closest('tr') as HTMLElement);

beforeEach(() => {
  vi.resetAllMocks();
  vi.mocked(fetchAiUsages).mockResolvedValue(usages);
  vi.mocked(fetchUploads).mockResolvedValue([]);
});

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

describe('UploadListView 목록', () => {
  it('비었을 때의 안내와 남은 횟수, AI 전송 안내를 보인다', () => {
    setup();

    expect(screen.getByText('올린 파일이 없습니다.')).toBeTruthy();
    expect(screen.getByText('17 / 20')).toBeTruthy();
    expect(screen.getByText(/AI로 보내질 수 있습니다/)).toBeTruthy();
    expect(screen.queryByText(AI_NOTICE_MESSAGE)).toBeNull();
  });

  it('순서 대기와 처리 중은 취소만 할 수 있다', () => {
    setup([
      upload({ id: 1, fileName: 'wait.csv', status: 'QUEUED' }),
      upload({ id: 2, fileName: 'run.csv', status: 'PROCESSING' }),
    ]);

    const waiting = rowOf('wait.csv');
    expect(waiting.getByText('순서 대기')).toBeTruthy();
    expect(waiting.getByText('앞 작업이 끝나면 시작합니다.')).toBeTruthy();
    expect(waiting.getByRole('button', { name: '취소' })).toBeTruthy();
    expect(waiting.queryByRole('link')).toBeNull();
    expect(rowOf('run.csv').getByText('처리 중')).toBeTruthy();
  });

  it('확인 대기는 건수와 확인 화면 링크, 버리기를 보인다', () => {
    setup([upload({ id: 7 })]);

    const row = rowOf('card.csv');
    expect(row.getByText('확인 대기')).toBeTruthy();
    expect(row.getByText('42건 · 오류 2 · 중복 3')).toBeTruthy();
    expect(row.getByRole('link', { name: '열기' }).getAttribute('href')).toBe('/uploads/7');
    expect(row.getByRole('button', { name: '버리기' })).toBeTruthy();
    expect(screen.getByText(AI_NOTICE_MESSAGE)).toBeTruthy();
  });

  it('0건이면 거래를 찾지 못했다고 보이고, 중복 확인 실패를 알린다', () => {
    setup([
      upload({ id: 1, fileName: 'empty.txt', candidateCount: 0, errorCount: 0, duplicateCount: 0 }),
      upload({ id: 2, fileName: 't.xlsx', sourceType: 'TEMPLATE', duplicateCheck: 'FAILED' }),
    ]);

    expect(rowOf('empty.txt').getByText('거래를 찾지 못했습니다')).toBeTruthy();
    expect(rowOf('t.xlsx').getByText(DUPLICATE_CHECK_FAILED_MESSAGE)).toBeTruthy();
    expect(rowOf('empty.txt').queryByText(DUPLICATE_CHECK_FAILED_MESSAGE)).toBeNull();
  });

  it('실패는 failureCode의 문구와 지우기를 보인다', () => {
    setup([upload({ status: 'FAILED', failureCode: 'SERVER_STOPPED' })]);

    const row = rowOf('card.csv');
    expect(row.getByText(UPLOAD_FAILURE_MESSAGES.SERVER_STOPPED)).toBeTruthy();
    expect(row.getByRole('button', { name: '지우기' })).toBeTruthy();
    expect(row.queryByRole('link')).toBeNull();
  });
});

describe('UploadListView 파일 올리기', () => {
  it('화면 검사에 걸리면 요청하지 않고 파일 선택 자리에 알린다', async () => {
    setup();

    await select(csv('photo.heic'));

    expect(screen.getByRole('alert').textContent).toContain(UNSUPPORTED_FILE_MESSAGE);
    expect(fetchAiUsages).not.toHaveBeenCalled();
    expect(createUpload).not.toHaveBeenCalled();
  });

  it('크기를 넘으면 요청하지 않는다', async () => {
    setup();
    const file = csv();
    Object.defineProperty(file, 'size', { value: 5 * 1024 * 1024 + 1 });

    await select(file);

    expect(screen.getByRole('alert').textContent).toContain(FILE_TOO_LARGE_MESSAGE);
    expect(createUpload).not.toHaveBeenCalled();
  });

  it('남은 횟수를 조회한 뒤 접수하고, 보내는 중에는 버튼을 막는다', async () => {
    const order: string[] = [];
    vi.mocked(fetchAiUsages).mockImplementation(async () => {
      order.push('usages');
      return usages;
    });
    let resolve: (value: Upload) => void = () => {};
    vi.mocked(createUpload).mockImplementation(() => {
      order.push('create');
      return new Promise((done) => (resolve = done));
    });
    setup();
    const file = csv('new.csv');

    await select(file);

    expect(order).toEqual(['usages', 'create']);
    expect(createUpload).toHaveBeenCalledWith(file);
    expect(screen.getByRole('status').textContent).toContain('파일을 보내는 중입니다');
    expect((screen.getByRole('button', { name: '파일 선택' }) as HTMLButtonElement).disabled).toBe(true);

    await act(async () => resolve(upload({ fileName: 'new.csv' })));

    expect(screen.getByText('new.csv')).toBeTruthy();
    expect(screen.queryByRole('status')).toBeNull();
    expect(order).toEqual(['usages', 'create', 'usages']);
  });

  it('429는 다시 쓸 수 있는 시각과 템플릿 안내를 함께 보인다', async () => {
    vi.mocked(createUpload).mockRejectedValue(
      httpError(429, 'AI_USAGE_LIMIT_EXCEEDED', 'AI 사용 한도를 초과했습니다.'),
    );
    setup();

    await select(csv());

    const text = screen.getByRole('alert').textContent;
    expect(text).toContain('AI 사용 한도를 초과했습니다.');
    expect(text).toContain('12월 30일 00:00부터 다시 쓸 수 있습니다.');
    expect(text).toContain(TEMPLATE_STILL_ALLOWED_MESSAGE);
    expect(notify).not.toHaveBeenCalled();
  });

  it.each([
    [503, 'UPLOAD_QUEUE_FULL', '지금은 올린 사람이 많습니다. 잠시 뒤 다시 올려주세요.'],
    [413, 'FILE_TOO_LARGE', FILE_TOO_LARGE_MESSAGE],
    [409, 'UPLOAD_IN_PROGRESS', '처리 중인 업로드가 있습니다.'],
  ])('%i %s는 BE 문구를 그대로 보이고 다시 보내지 않는다', async (status, code, message) => {
    vi.mocked(createUpload).mockRejectedValue(httpError(status, code, message));
    setup();

    await select(csv());

    expect(screen.getByRole('alert').textContent).toBe(message);
    expect(createUpload).toHaveBeenCalledTimes(1);
    expect(fetchUploads).not.toHaveBeenCalled();
    expect(notify).not.toHaveBeenCalled();
  });

  it('응답이 없으면 목록을 다시 불러온 뒤 기본 문구를 보인다', async () => {
    vi.mocked(createUpload).mockRejectedValue(new AxiosError('Network Error'));
    vi.mocked(fetchUploads).mockResolvedValue([upload({ fileName: 'accepted.csv', status: 'QUEUED' })]);
    setup();

    await select(csv());

    expect(screen.getByText('accepted.csv')).toBeTruthy();
    expect(screen.getByRole('alert').textContent).toBe(DEFAULT_MESSAGE);
  });

  it('파일을 여러 개 놓으면 올리지 않는다', async () => {
    setup();

    await act(async () => {
      fireEvent.drop(screen.getByTestId('upload-drop'), { dataTransfer: { files: [csv('a.csv'), csv('b.csv')] } });
    });

    expect(screen.getByRole('alert').textContent).toBe('한 번에 파일 1개만 올릴 수 있습니다.');
    expect(createUpload).not.toHaveBeenCalled();
  });
});

describe('UploadListView 템플릿', () => {
  it('받은 파일을 정한 이름으로 저장한다', async () => {
    const blob = new Blob(['x']);
    vi.mocked(downloadUploadTemplate).mockResolvedValue(blob);
    URL.createObjectURL = vi.fn(() => 'blob:template');
    URL.revokeObjectURL = vi.fn();
    const saved: string[] = [];
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
      saved.push(`${this.download} ${this.href}`);
    });
    setup();

    await act(async () => fireEvent.click(screen.getByRole('button', { name: '템플릿 내려받기' })));

    expect(URL.createObjectURL).toHaveBeenCalledWith(blob);
    expect(saved).toEqual([`${UPLOAD_TEMPLATE_FILE_NAME} blob:template`]);
    expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:template');
  });

  it('실패하면 기본 문구를 보인다', async () => {
    const error = httpError(500, '', '');
    Object.assign(error.response!, { data: new Blob(['{}']) }); // blob 요청은 실패 본문도 Blob이다
    vi.mocked(downloadUploadTemplate).mockRejectedValue(error);
    setup();

    await act(async () => fireEvent.click(screen.getByRole('button', { name: '템플릿 내려받기' })));

    expect(notify).toHaveBeenCalledWith(DEFAULT_MESSAGE);
  });
});
