import { act, renderHook } from '@testing-library/react';
import type { ChangeEvent, CompositionEvent } from 'react';
import { useState } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { searchTags } from '../api/tag.api';
import type { TagSuggestion } from '../types/ledger.types';
import { useTagInput } from './useTagInput';

vi.mock('../api/tag.api', () => ({ searchTags: vi.fn() }));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));

const suggestion = (id: number, name: string): TagSuggestion => ({
  id,
  name,
  usageCount: 12,
  lastUsedAt: '2026-12-14T03:30:00Z',
});

function useHarness(initial: string[] = []) {
  const [tags, setTags] = useState(initial);
  const input = useTagInput({
    tags,
    onAddTag: (tag) => setTags((current) => [...current, tag]),
    onRemoveTag: (tag) => setTags((current) => current.filter((item) => item !== tag)),
  });
  return { tags, input };
}

type Hook = { current: ReturnType<typeof useHarness> };

function type(result: Hook, value: string, isComposing = false) {
  act(() => {
    result.current.input.onChange({ target: { value }, nativeEvent: { isComposing } } as unknown as ChangeEvent<HTMLInputElement>);
  });
}

async function advance(ms: number) {
  await act(async () => {
    await vi.advanceTimersByTimeAsync(ms);
  });
}

function deferred<T>() {
  let resolve!: (value: T) => void;
  const promise = new Promise<T>((done) => {
    resolve = done;
  });
  return { promise, resolve };
}

describe('useTagInput', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    vi.clearAllMocks();
    vi.mocked(searchTags).mockResolvedValue([]);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  describe('rule errors and IME (T1)', () => {
    it('shows a rule error right away for a non-composing value', () => {
      const { result } = renderHook(() => useHarness());

      type(result, 'ab!');

      expect(result.current.input.ruleError).toBe('태그는 한글, 영문, 숫자만 입력할 수 있습니다.');
    });

    it('shows no rule error while composing and checks the finished value', () => {
      const { result } = renderHook(() => useHarness());

      type(result, 'ㅈ', true);
      expect(result.current.input.ruleError).toBeUndefined();

      act(() => result.current.input.onCompositionStart());
      type(result, 'ㅋㅋ', true);
      expect(result.current.input.ruleError).toBeUndefined();

      act(() =>
        result.current.input.onCompositionEnd({ currentTarget: { value: 'ㅋㅋ' } } as CompositionEvent<HTMLInputElement>),
      );
      expect(result.current.input.ruleError).toBe('태그는 한글, 영문, 숫자만 입력할 수 있습니다.');
    });

    it('accepts a finished syllable after composition ends', () => {
      const { result } = renderHook(() => useHarness());

      act(() => result.current.input.onCompositionStart());
      act(() =>
        result.current.input.onCompositionEnd({ currentTarget: { value: '점' } } as CompositionEvent<HTMLInputElement>),
      );

      expect(result.current.input.value).toBe('점');
      expect(result.current.input.ruleError).toBeUndefined();
    });

    it('reports the duplicate and the 10-tag limit', () => {
      const { result } = renderHook(() => useHarness(['Lunch']));
      type(result, 'lunch');
      expect(result.current.input.ruleError).toBe('이미 추가한 태그입니다.');

      const ten = Array.from({ length: 10 }, (_, index) => `t${index}`);
      const full = renderHook(() => useHarness(ten));
      type(full.result, 'new');
      expect(full.result.current.input.ruleError).toBe('태그는 10개까지 입력할 수 있습니다.');
    });
  });

  describe('debounced search (T2)', () => {
    it('searches 300ms after the last input, not before', async () => {
      const { result } = renderHook(() => useHarness());

      type(result, '점');
      await advance(299);
      expect(searchTags).not.toHaveBeenCalled();

      await advance(1);
      expect(searchTags).toHaveBeenCalledTimes(1);
      expect(vi.mocked(searchTags).mock.calls[0][0]).toBe('점');
    });

    it('restarts the wait when the input changes again', async () => {
      const { result } = renderHook(() => useHarness());

      type(result, '점');
      await advance(200);
      type(result, '점심');
      await advance(299);
      expect(searchTags).not.toHaveBeenCalled();

      await advance(1);
      expect(searchTags).toHaveBeenCalledTimes(1);
      expect(vi.mocked(searchTags).mock.calls[0][0]).toBe('점심');
    });

    it('does not search while composing, for an empty value or for a rule error', async () => {
      const { result } = renderHook(() => useHarness());

      type(result, 'ㅈ', true);
      await advance(500);
      type(result, '');
      await advance(500);
      type(result, 'a!');
      await advance(500);

      expect(searchTags).not.toHaveBeenCalled();
    });
  });

  describe('same name guidance (T2, T3)', () => {
    it('shows the existing tag instead of create when a result has the same name ignoring case', async () => {
      vi.mocked(searchTags).mockResolvedValue([suggestion(1, 'Lunch'), suggestion(2, 'Lunchbox')]);
      const { result } = renderHook(() => useHarness());

      type(result, 'lunch');
      await advance(300);

      expect(result.current.input.suggestions).toHaveLength(2);
      expect(result.current.input.existingMatch).toEqual(suggestion(1, 'Lunch'));
      expect(result.current.input.canCreate).toBe(false);
    });

    it('offers create only after the result arrives and has no same name', async () => {
      const pending = deferred<TagSuggestion[]>();
      vi.mocked(searchTags).mockReturnValue(pending.promise);
      const { result } = renderHook(() => useHarness());

      type(result, '점심');
      await advance(300);
      expect(result.current.input.canCreate).toBe(false);

      await act(async () => pending.resolve([suggestion(2, '점심1')]));

      expect(result.current.input.existingMatch).toBeUndefined();
      expect(result.current.input.canCreate).toBe(true);
    });

    it('does not offer create for a rule error', async () => {
      const { result } = renderHook(() => useHarness());

      type(result, 'a!');
      await advance(300);

      expect(result.current.input.canCreate).toBe(false);
    });
  });

  describe('stale responses (T4)', () => {
    it('keeps the latest result when an older response arrives later', async () => {
      const first = deferred<TagSuggestion[]>();
      const second = deferred<TagSuggestion[]>();
      vi.mocked(searchTags).mockReturnValueOnce(first.promise).mockReturnValueOnce(second.promise);
      const { result } = renderHook(() => useHarness());

      type(result, 'a');
      await advance(300);
      type(result, 'ab');
      await advance(300);
      expect(searchTags).toHaveBeenCalledTimes(2);

      await act(async () => second.resolve([suggestion(2, 'ab1')]));
      await act(async () => first.resolve([suggestion(1, 'a1')]));

      expect(result.current.input.suggestions).toEqual([suggestion(2, 'ab1')]);
    });

    it('aborts the previous request signal when a new search starts', async () => {
      const { result } = renderHook(() => useHarness());

      type(result, 'a');
      await advance(300);
      const firstSignal = vi.mocked(searchTags).mock.calls[0][1] as AbortSignal;
      expect(firstSignal.aborted).toBe(false);

      type(result, 'ab');

      expect(firstSignal.aborted).toBe(true);
    });
  });

  describe('chips (T6)', () => {
    it('adds a created tag, clears the input and counts chips', async () => {
      const { result } = renderHook(() => useHarness());
      type(result, '회식');
      await advance(300);

      act(() => result.current.input.onCreate());

      expect(result.current.tags).toEqual(['회식']);
      expect(result.current.input.value).toBe('');
    });

    it('adds the existing tag in its stored form when it is picked', async () => {
      vi.mocked(searchTags).mockResolvedValue([suggestion(1, 'Lunch')]);
      const { result } = renderHook(() => useHarness());
      type(result, 'lunch');
      await advance(300);

      act(() => result.current.input.onSelectExisting(suggestion(1, 'Lunch')));

      expect(result.current.tags).toEqual(['Lunch']);
      expect(result.current.input.value).toBe('');
    });

    it('does not create when create is not allowed', async () => {
      const { result } = renderHook(() => useHarness());
      type(result, 'a!');
      await advance(300);

      act(() => result.current.input.onCreate());

      expect(result.current.tags).toEqual([]);
    });

    it('submits the input with Enter: picks the existing tag, else creates', async () => {
      vi.mocked(searchTags).mockResolvedValueOnce([suggestion(1, 'Lunch')]).mockResolvedValueOnce([]);
      const { result } = renderHook(() => useHarness());

      type(result, 'lunch');
      await advance(300);
      act(() => result.current.input.onSubmitInput());
      expect(result.current.tags).toEqual(['Lunch']);

      type(result, '회식');
      await advance(300);
      act(() => result.current.input.onSubmitInput());
      expect(result.current.tags).toEqual(['Lunch', '회식']);
    });

    it('removes a chip', () => {
      const { result } = renderHook(() => useHarness(['점심', '회사']));

      act(() => result.current.input.onRemove('점심'));

      expect(result.current.tags).toEqual(['회사']);
    });

    it('does not add the 11th tag', async () => {
      const ten = Array.from({ length: 10 }, (_, index) => `t${index}`);
      vi.mocked(searchTags).mockResolvedValue([suggestion(1, 'extra')]);
      const { result } = renderHook(() => useHarness(ten));
      type(result, 'extra');
      await advance(300);

      act(() => result.current.input.onSelectExisting(suggestion(1, 'extra')));

      expect(result.current.tags).toHaveLength(10);
    });
  });
});
