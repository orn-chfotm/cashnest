'use client';

import { isAxiosError } from 'axios';
import { useEffect, useState, type ChangeEvent, type CompositionEvent } from 'react';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { searchTags } from '../api/tag.api';
import { canCreateTag, isSameTag, normalizeTag, validateTag } from '../schemas/tag.schema';
import type { TagSuggestion } from '../types/ledger.types';

const SEARCH_DELAY_MS = 300;

interface UseTagInputOptions {
  tags: string[]; // confirmed tags (chips), owned by the form
  onAddTag: (tag: string) => void;
  onRemoveTag: (tag: string) => void;
}

export function useTagInput({ tags, onAddTag, onRemoveTag }: UseTagInputOptions) {
  const [value, setValue] = useState('');
  const [isComposing, setIsComposing] = useState(false);
  const [suggestions, setSuggestions] = useState<TagSuggestion[]>([]);
  const [resolvedKeyword, setResolvedKeyword] = useState<string>(); // keyword the suggestions answer

  const keyword = normalizeTag(value);
  // No rule error while composing (IME): the finished value is checked after composition ends (T1)
  const ruleError = isComposing || value === '' ? undefined : validateTag(value, tags);
  const shouldSearch = !isComposing && keyword !== '' && validateTag(value, tags) === undefined;

  // Debounced lookup. The cleanup aborts the previous request and the aborted flag drops its late response (T4).
  useEffect(() => {
    if (!shouldSearch) {
      return;
    }
    const controller = new AbortController();
    const timer = setTimeout(async () => {
      try {
        const result = await searchTags(keyword, controller.signal);
        if (!controller.signal.aborted) {
          setSuggestions(result);
          setResolvedKeyword(keyword);
        }
      } catch (error) {
        if (controller.signal.aborted || (isAxiosError(error) && error.code === 'ERR_CANCELED')) {
          return;
        }
        setSuggestions([]);
        setResolvedKeyword(keyword); // a failed lookup does not block creating (BE reuses the same name)
        handleRequestError(error);
      }
    }, SEARCH_DELAY_MS);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [shouldSearch, keyword]);

  const isResolved = resolvedKeyword === keyword;
  const existingMatch = shouldSearch && isResolved ? suggestions.find((item) => isSameTag(item.name, keyword)) : undefined;
  const canCreate = shouldSearch && isResolved && canCreateTag(value, tags, suggestions);

  const clear = () => {
    setValue('');
    setSuggestions([]);
    setResolvedKeyword(undefined);
  };

  const onChange = (event: ChangeEvent<HTMLInputElement>) => {
    setValue(event.target.value);
    setIsComposing((event.nativeEvent as InputEvent).isComposing === true);
  };

  const onCompositionStart = () => setIsComposing(true);

  const onCompositionEnd = (event: CompositionEvent<HTMLInputElement>) => {
    setValue(event.currentTarget.value);
    setIsComposing(false);
  };

  // Pick an existing tag: added in its stored form (e.g. "Lunch" for "lunch")
  const onSelectExisting = (suggestion: TagSuggestion) => {
    if (validateTag(suggestion.name, tags) !== undefined) {
      return;
    }
    onAddTag(suggestion.name);
    clear();
  };

  const onCreate = () => {
    if (!canCreate) {
      return;
    }
    onAddTag(keyword);
    clear();
  };

  // Enter: the existing same-name tag first, otherwise create
  const onSubmitInput = () => {
    if (existingMatch) {
      onSelectExisting(existingMatch);
    } else {
      onCreate();
    }
  };

  return {
    value,
    ruleError,
    suggestions,
    existingMatch,
    canCreate,
    count: tags.length,
    onChange,
    onCompositionStart,
    onCompositionEnd,
    onSelectExisting,
    onCreate,
    onSubmitInput,
    onRemove: onRemoveTag,
  };
}
