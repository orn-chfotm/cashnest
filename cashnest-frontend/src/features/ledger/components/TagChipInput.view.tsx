'use client';

import { X } from 'lucide-react';
import { useId, useState, type KeyboardEvent } from 'react';
import { cn } from '@/shared/lib/utils';
import { FieldErrorView } from '@/shared/ui/FieldError.view';
import { useTagInput } from '../hooks/useTagInput';
import { formatLastUsed } from '../lib/seoulDate';
import { TAG_MAX_COUNT, validateTag } from '../schemas/tag.schema';
import type { TagSuggestion } from '../types/ledger.types';

interface TagChipInputProps {
  tags: string[];
  onAddTag: (tag: string) => void;
  onRemoveTag: (tag: string) => void;
  error?: string; // form level tag error (BE details, `tags[0]` included)
}

type Option = { kind: 'create' } | { kind: 'existing'; suggestion: TagSuggestion; sameName: boolean };

// Chip input combobox: chips inside the field, the result list below it (B-plan 2b).
export function TagChipInputView({ tags, onAddTag, onRemoveTag, error }: TagChipInputProps) {
  const tagInput = useTagInput({ tags, onAddTag, onRemoveTag });
  const inputId = useId();
  const listId = useId();
  const [dismissed, setDismissed] = useState(false); // Esc closed the list until the next input
  const [activeIndex, setActiveIndex] = useState(0);

  const { existingMatch, canCreate, suggestions } = tagInput;
  const options: Option[] = [];
  if (existingMatch) {
    options.push({ kind: 'existing', suggestion: existingMatch, sameName: true });
  } else if (canCreate) {
    options.push({ kind: 'create' });
  }
  // Other prefix matches only for the keyword whose answer arrived (existingMatch or canCreate implies it)
  if (existingMatch || canCreate) {
    suggestions
      .filter((item) => item !== existingMatch && validateTag(item.name, tags) === undefined)
      .forEach((suggestion) => options.push({ kind: 'existing', suggestion, sameName: false }));
  }

  const isOpen = options.length > 0 && !dismissed;
  const active = Math.min(activeIndex, Math.max(options.length - 1, 0));
  const optionId = (index: number) => `${listId}-option-${index}`;
  const message = tagInput.ruleError ?? error;

  const pick = (option: Option | undefined) => {
    if (!option) {
      return;
    }
    if (option.kind === 'create') {
      tagInput.onCreate();
    } else {
      tagInput.onSelectExisting(option.suggestion);
    }
  };

  const onKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    const composing = event.nativeEvent.isComposing || event.keyCode === 229;
    if (event.key === 'Enter') {
      event.preventDefault(); // Enter never submits the surrounding form
      if (!composing && isOpen) {
        pick(options[active]);
      }
      return;
    }
    if (composing) {
      return;
    }
    if ((event.key === 'ArrowDown' || event.key === 'ArrowUp') && isOpen) {
      event.preventDefault();
      const step = event.key === 'ArrowDown' ? 1 : -1;
      setActiveIndex((active + step + options.length) % options.length);
      return;
    }
    if (event.key === 'Escape' && isOpen) {
      // Close the list only: the event must not reach the dialog behind it
      event.preventDefault();
      event.stopPropagation();
      setDismissed(true);
    }
  };

  return (
    <div>
      <div
        className={cn(
          'flex min-h-9 flex-wrap items-center gap-1.5 rounded-lg border bg-transparent px-2 py-1 focus-within:ring-3',
          message ? 'border-destructive ring-destructive/20' : 'border-input focus-within:border-ring focus-within:ring-ring/50',
        )}
      >
        {tags.map((tag) => (
          <span key={tag} className="inline-flex items-center gap-0.5 rounded-full bg-blue-100 py-0.5 pr-1 pl-2 text-xs font-semibold text-primary">
            #{tag}
            <button
              type="button"
              aria-label={`${tag} 태그 삭제`}
              onClick={() => onRemoveTag(tag)}
              className="rounded-full p-0.5 hover:bg-blue-200"
            >
              <X className="size-3" aria-hidden="true" />
            </button>
          </span>
        ))}
        <input
          id={inputId}
          role="combobox"
          aria-label="태그"
          aria-autocomplete="list"
          aria-expanded={isOpen}
          aria-controls={isOpen ? listId : undefined}
          aria-activedescendant={isOpen ? optionId(active) : undefined}
          aria-invalid={message ? true : undefined}
          autoComplete="off"
          placeholder={`태그 입력 (${tagInput.count}/${TAG_MAX_COUNT})`}
          value={tagInput.value}
          onChange={(event) => {
            tagInput.onChange(event);
            setDismissed(false);
            setActiveIndex(0);
          }}
          onCompositionStart={tagInput.onCompositionStart}
          onCompositionEnd={tagInput.onCompositionEnd}
          onKeyDown={onKeyDown}
          onFocus={() => setDismissed(false)}
          onBlur={() => setDismissed(true)}
          className="min-w-24 flex-1 bg-transparent py-0.5 text-sm outline-none placeholder:text-muted-foreground"
        />
      </div>
      <FieldErrorView message={message} />

      {isOpen && (
        <ul
          id={listId}
          role="listbox"
          aria-label="태그 검색 결과"
          className="mt-1 overflow-hidden rounded-lg border bg-background shadow-md"
        >
          {options.map((option, index) => (
            <li
              key={option.kind === 'create' ? 'create' : option.suggestion.id}
              id={optionId(index)}
              role="option"
              aria-selected={index === active}
              onMouseDown={(event) => event.preventDefault()} // keep the focus in the input
              onClick={() => pick(option)}
              className={cn(
                'flex cursor-pointer items-center justify-between gap-2 px-2.5 py-1.5 text-xs',
                index === active && 'bg-blue-50',
              )}
            >
              {option.kind === 'create' ? (
                <>
                  <span className="font-semibold text-primary">&quot;{tagInput.value.trim()}&quot; 새로 만들기</span>
                  <span className="text-muted-foreground">같은 이름 태그 없음</span>
                </>
              ) : (
                <>
                  <span className="min-w-0">
                    <b className="block truncate">
                      #{option.suggestion.name} {option.suggestion.usageCount}건, 마지막 사용{' '}
                      {formatLastUsed(option.suggestion.lastUsedAt)}
                    </b>
                    {option.sameName && (
                      <span className="text-muted-foreground">같은 이름 태그가 있어 새로 만들 수 없습니다</span>
                    )}
                  </span>
                  <span className="shrink-0 rounded-md bg-primary px-2 py-1 font-semibold text-primary-foreground">
                    고르기
                  </span>
                </>
              )}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
