import { act, cleanup, fireEvent, render, screen } from '@testing-library/react';
import { useState } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { searchTags } from '../api/tag.api';
import type { TagSuggestion } from '../types/ledger.types';
import { TagChipInputView } from './TagChipInput.view';

vi.mock('../api/tag.api', () => ({ searchTags: vi.fn() }));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));

const LUNCH: TagSuggestion = { id: 3, name: '점심', usageCount: 12, lastUsedAt: '2026-12-14T03:30:00Z' };
const LUNCH_BOX: TagSuggestion = { id: 4, name: '점심2', usageCount: 1, lastUsedAt: '2026-12-10T03:30:00Z' };

function Harness({ initial = [], error }: { initial?: string[]; error?: string }) {
  const [tags, setTags] = useState(initial);
  return (
    <TagChipInputView
      tags={tags}
      error={error}
      onAddTag={(tag) => setTags((current) => [...current, tag])}
      onRemoveTag={(tag) => setTags((current) => current.filter((item) => item !== tag))}
    />
  );
}

const combobox = () => screen.getByRole('combobox', { name: /태그/ });

function type(value: string) {
  fireEvent.change(combobox(), { target: { value } });
}

// the debounce is 300ms; the lookup resolves in the awaited microtasks
async function settle() {
  await act(async () => {
    await vi.advanceTimersByTimeAsync(300);
  });
}

beforeEach(() => {
  vi.useFakeTimers();
  vi.mocked(searchTags).mockResolvedValue([]);
});
afterEach(() => {
  cleanup();
  vi.useRealTimers();
  vi.clearAllMocks();
});

describe('TagChipInputView combobox (T6, R25)', () => {
  it('is a combobox with a count placeholder and a collapsed list', () => {
    render(<Harness initial={['점심', '회사']} />);

    const input = combobox();
    expect(input.getAttribute('placeholder')).toBe('태그 입력 (2/10)');
    expect(input.getAttribute('aria-expanded')).toBe('false');
    expect(input.getAttribute('aria-autocomplete')).toBe('list');
    expect(screen.queryByRole('listbox')).toBeNull();
  });

  it('shows chips with a remove button named "<태그> 태그 삭제" and removes one by one', () => {
    render(<Harness initial={['점심', '회사']} />);

    expect(screen.getByText('#점심')).toBeTruthy();
    expect(screen.getByText('#회사')).toBeTruthy();

    fireEvent.click(screen.getByRole('button', { name: '점심 태그 삭제' }));

    expect(screen.queryByText('#점심')).toBeNull();
    expect(screen.getByText('#회사')).toBeTruthy();
    expect(combobox().getAttribute('placeholder')).toBe('태그 입력 (1/10)');
  });

  it('opens a listbox wired by aria-controls and aria-activedescendant when a result exists', async () => {
    vi.mocked(searchTags).mockResolvedValue([LUNCH]);
    render(<Harness />);

    type('점심');
    await settle();

    const input = combobox();
    const listbox = screen.getByRole('listbox');
    expect(input.getAttribute('aria-expanded')).toBe('true');
    expect(input.getAttribute('aria-controls')).toBe(listbox.id);
    const options = screen.getAllByRole('option');
    expect(input.getAttribute('aria-activedescendant')).toBe(options[0].id);
  });
});

describe('TagChipInputView rules (T1)', () => {
  it('shows the BE rule message for a special character and does not search', async () => {
    render(<Harness />);

    type('점심!');
    await settle();

    expect(screen.getByRole('alert').textContent).toBe('태그는 한글, 영문, 숫자만 입력할 수 있습니다.');
    expect(combobox().getAttribute('aria-invalid')).toBe('true');
    expect(searchTags).not.toHaveBeenCalled();
  });

  it('shows the length message for 21 characters', () => {
    render(<Harness />);

    type('a'.repeat(21));

    expect(screen.getByRole('alert').textContent).toBe('태그는 20자 이하로 입력해주세요.');
  });

  it('tells that the tag is already in the form, ignoring case', () => {
    render(<Harness initial={['Lunch']} />);

    type('lunch');

    expect(screen.getByRole('alert').textContent).toBe('이미 추가한 태그입니다.');
  });

  it('shows the 10 tag limit message when an 11th is typed', () => {
    render(<Harness initial={['a1', 'a2', 'a3', 'a4', 'a5', 'a6', 'a7', 'a8', 'a9', 'a10']} />);

    type('회식');

    expect(screen.getByRole('alert').textContent).toBe('태그는 10개까지 입력할 수 있습니다.');
  });

  it('shows the form level error below the input', () => {
    render(<Harness error="태그는 10개까지 입력할 수 있습니다." />);

    expect(screen.getByRole('alert').textContent).toBe('태그는 10개까지 입력할 수 있습니다.');
  });

  it('shows no rule error while an IME composition is in progress, then checks the finished value', () => {
    render(<Harness />);
    const input = combobox();

    fireEvent.compositionStart(input);
    fireEvent.input(input, { target: { value: 'ㅈ' }, isComposing: true });
    expect(screen.queryByRole('alert')).toBeNull();

    fireEvent.compositionEnd(input);
    expect(screen.getByRole('alert').textContent).toBe('태그는 한글, 영문, 숫자만 입력할 수 있습니다.');
  });
});

describe('TagChipInputView suggestions (T2, T3, T4)', () => {
  it('does not search before the 300ms debounce and searches once after it', async () => {
    render(<Harness />);

    type('점심');
    await act(async () => {
      await vi.advanceTimersByTimeAsync(299);
    });
    expect(searchTags).not.toHaveBeenCalled();

    await act(async () => {
      await vi.advanceTimersByTimeAsync(1);
    });
    expect(searchTags).toHaveBeenCalledTimes(1);
    expect(vi.mocked(searchTags).mock.calls[0][0]).toBe('점심');
  });

  it('shows the same-name tag with its usage and Asia/Seoul last use, with 고르기 and no 새로 만들기', async () => {
    vi.mocked(searchTags).mockResolvedValue([LUNCH]);
    render(<Harness />);

    type('점심');
    await settle();

    const option = screen.getByRole('option');
    expect(option.textContent).toContain('#점심 12건, 마지막 사용 12월 14일 12:30');
    expect(option.textContent).toContain('같은 이름 태그가 있어 새로 만들 수 없습니다');
    expect(option.textContent).toContain('고르기');
    expect(screen.queryByText(/새로 만들기/)).toBeNull();
  });

  it('adds the stored form of the existing tag when it is picked and clears the input', async () => {
    vi.mocked(searchTags).mockResolvedValue([{ ...LUNCH, name: 'Lunch' }]);
    render(<Harness />);

    type('lunch');
    await settle();
    fireEvent.click(screen.getByRole('option'));

    expect(screen.getByText('#Lunch')).toBeTruthy();
    expect((combobox() as HTMLInputElement).value).toBe('');
    expect(screen.queryByRole('listbox')).toBeNull();
  });

  it('offers "<태그>" 새로 만들기 with 같은 이름 태그 없음 when no same-name tag exists, and adds it', async () => {
    render(<Harness />);

    type('회식');
    await settle();

    const option = screen.getByRole('option');
    expect(option.textContent).toContain('"회식" 새로 만들기');
    expect(option.textContent).toContain('같은 이름 태그 없음');

    fireEvent.click(option);

    expect(screen.getByText('#회식')).toBeTruthy();
  });

  it('does not let a late response of an earlier input overwrite the latest result', async () => {
    let resolveFirst: (value: TagSuggestion[]) => void = () => undefined;
    vi.mocked(searchTags)
      .mockImplementationOnce(() => new Promise<TagSuggestion[]>((resolve) => (resolveFirst = resolve)))
      .mockResolvedValueOnce([LUNCH]);
    render(<Harness />);

    type('점');
    await settle();
    type('점심');
    await settle();
    await act(async () => {
      resolveFirst([{ id: 9, name: '점', usageCount: 1, lastUsedAt: '2026-12-01T00:00:00Z' }]);
    });

    const options = screen.getAllByRole('option');
    expect(options).toHaveLength(1);
    expect(options[0].textContent).toContain('#점심 12건');
  });
});

describe('TagChipInputView keyboard (T6)', () => {
  async function openWithTwoResults() {
    vi.mocked(searchTags).mockResolvedValue([LUNCH, LUNCH_BOX]);
    render(<Harness />);
    type('점심');
    await settle();
    return screen.getAllByRole('option');
  }

  it('moves the active option with ArrowDown and ArrowUp, wrapping around', async () => {
    const options = await openWithTwoResults();
    const input = combobox();
    expect(input.getAttribute('aria-activedescendant')).toBe(options[0].id);

    fireEvent.keyDown(input, { key: 'ArrowDown' });
    expect(input.getAttribute('aria-activedescendant')).toBe(options[1].id);
    expect(options[1].getAttribute('aria-selected')).toBe('true');

    fireEvent.keyDown(input, { key: 'ArrowDown' });
    expect(input.getAttribute('aria-activedescendant')).toBe(options[0].id);

    fireEvent.keyDown(input, { key: 'ArrowUp' });
    expect(input.getAttribute('aria-activedescendant')).toBe(options[1].id);
  });

  it('picks the active option with Enter', async () => {
    await openWithTwoResults();
    const input = combobox();

    fireEvent.keyDown(input, { key: 'ArrowDown' });
    fireEvent.keyDown(input, { key: 'Enter' });

    expect(screen.getByText('#점심2')).toBeTruthy();
  });

  it('never submits the surrounding form with Enter', async () => {
    await openWithTwoResults();
    const notPrevented = fireEvent.keyDown(combobox(), { key: 'Enter' });

    expect(notPrevented).toBe(false);
  });

  it('does not act on Enter while an IME composition is in progress', async () => {
    await openWithTwoResults();

    fireEvent.keyDown(combobox(), { key: 'Enter', isComposing: true });

    expect(screen.queryByText('#점심')).toBeNull();
  });

  it('closes only the list with Esc and lets a second Esc reach the dialog', async () => {
    await openWithTwoResults();
    const reachedDocument = vi.fn();
    document.addEventListener('keydown', reachedDocument);

    fireEvent.keyDown(combobox(), { key: 'Escape' });

    expect(screen.queryByRole('listbox')).toBeNull();
    expect(combobox().getAttribute('aria-expanded')).toBe('false');
    expect(reachedDocument).not.toHaveBeenCalled();

    fireEvent.keyDown(combobox(), { key: 'Escape' });

    expect(reachedDocument).toHaveBeenCalledTimes(1);
    document.removeEventListener('keydown', reachedDocument);
  });
});
