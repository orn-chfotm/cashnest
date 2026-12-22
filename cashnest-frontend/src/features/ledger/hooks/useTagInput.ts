'use client';

import { isAxiosError } from 'axios';
import { useEffect, useState, type ChangeEvent, type CompositionEvent } from 'react';
import { handleRequestError } from '@/shared/api/handleRequestError';
import { searchTags } from '../api/tag.api';
import { canCreateTag, isSameTag, normalizeTag, validateTag } from '../schemas/tag.schema';
import type { TagSuggestion } from '../types/ledger.types';

const SEARCH_DELAY_MS = 300;

interface UseTagInputOptions {
  tags: string[]; // 확정된 태그(칩), 폼이 소유한다
  onAddTag: (tag: string) => void;
  onRemoveTag: (tag: string) => void;
}

export function useTagInput({ tags, onAddTag, onRemoveTag }: UseTagInputOptions) {
  const [value, setValue] = useState('');
  const [isComposing, setIsComposing] = useState(false);
  const [suggestions, setSuggestions] = useState<TagSuggestion[]>([]);
  const [resolvedKeyword, setResolvedKeyword] = useState<string>(); // 추천 목록이 응답한 키워드

  const keyword = normalizeTag(value);
  // 조합 중(IME)에는 규칙 오류를 내지 않는다: 완성된 값은 조합이 끝난 뒤 검사한다 (T1)
  const ruleError = isComposing || value === '' ? undefined : validateTag(value, tags);
  const shouldSearch = !isComposing && keyword !== '' && validateTag(value, tags) === undefined;

  // 디바운스한 조회. cleanup이 이전 요청을 취소하고 aborted 플래그가 늦게 온 응답을 버린다 (T4).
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
        setResolvedKeyword(keyword); // 조회가 실패해도 생성을 막지 않는다(BE가 같은 이름을 재사용한다)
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

  // 기존 태그 선택: 저장된 형태로 추가한다(예: "lunch"를 입력해도 "Lunch")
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

  // Enter: 같은 이름의 기존 태그를 우선하고, 없으면 새로 만든다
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
