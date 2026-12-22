'use client';

import { X } from 'lucide-react';
import { useId, useState, type KeyboardEvent } from 'react';
import { FieldErrorView } from '@/shared/ui/FieldError.view';
import { cn } from '@/shared/lib/utils';
import { useTagInput } from '../hooks/useTagInput';
import type { FilterTag } from '../hooks/useLedgerSearchFilter';
import { formatLastUsed } from '../lib/seoulDate';

const NO_TAGS: string[] = [];
const noop = () => {};
const UNKNOWN_TAG_NAME = '선택한 태그';

interface LedgerSearchTagFilterProps {
  tag: FilterTag | null;
  onChange: (tag: FilterTag | null) => void;
}

// 필터할 태그 하나(T5): 폼의 태그 입력과 같은 GET /api/tags에서 골라 칩으로 보여 준다.
// 이미 있는 태그만 고를 수 있다(여기서는 아무것도 만들지 않는다).
export function LedgerSearchTagFilterView({ tag, onChange }: LedgerSearchTagFilterProps) {
  if (tag) {
    const name = tag.name ?? UNKNOWN_TAG_NAME;
    return (
      <div className="flex min-h-9 items-center rounded-lg border border-input px-2 py-1">
        <span className="inline-flex items-center gap-0.5 rounded-full bg-blue-100 py-0.5 pr-1 pl-2 text-xs font-semibold text-primary">
          #{name}
          <button
            type="button"
            aria-label={`${name} 태그 삭제`}
            onClick={() => onChange(null)}
            className="rounded-full p-0.5 hover:bg-blue-200"
          >
            <X className="size-3" aria-hidden="true" />
          </button>
        </span>
      </div>
    );
  }
  return <TagPicker onPick={(picked) => onChange({ id: picked.id, name: picked.name })} />;
}

function TagPicker({ onPick }: { onPick: (tag: { id: number; name: string }) => void }) {
  const tagInput = useTagInput({ tags: NO_TAGS, onAddTag: noop, onRemoveTag: noop });
  const listId = useId();
  const [dismissed, setDismissed] = useState(false);
  const [activeIndex, setActiveIndex] = useState(0);

  const { suggestions, existingMatch, canCreate } = tagInput;
  const answered = Boolean(existingMatch) || canCreate; // 입력한 키워드의 응답이 도착했다
  const options = answered ? suggestions : [];
  const isOpen = options.length > 0 && !dismissed;
  const active = Math.min(activeIndex, Math.max(options.length - 1, 0));
  const message = tagInput.ruleError;

  const onKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    const composing = event.nativeEvent.isComposing || event.keyCode === 229;
    if (event.key === 'Enter') {
      if (tagInput.value.trim() === '') {
        return; // 입력이 비어 있으면 검색 폼을 제출한다
      }
      event.preventDefault();
      if (!composing && isOpen) {
        onPick(options[active]);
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
      event.preventDefault();
      event.stopPropagation(); // 뒤의 시트가 아니라 목록을 닫는다
      setDismissed(true);
    }
  };

  return (
    <div>
      <input
        role="combobox"
        aria-label="태그"
        aria-autocomplete="list"
        aria-expanded={isOpen}
        aria-controls={isOpen ? listId : undefined}
        aria-invalid={message ? true : undefined}
        autoComplete="off"
        placeholder="태그 이름으로 찾기"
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
        className="h-9 w-full min-w-0 rounded-lg border border-input bg-transparent px-2.5 text-sm outline-none placeholder:text-muted-foreground focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 aria-invalid:border-destructive"
      />
      <FieldErrorView message={message} />
      {isOpen && (
        <ul id={listId} role="listbox" aria-label="태그 검색 결과" className="mt-1 overflow-hidden rounded-lg border bg-background shadow-md">
          {options.map((suggestion, index) => (
            <li
              key={suggestion.id}
              role="option"
              aria-selected={index === active}
              onMouseDown={(event) => event.preventDefault()}
              onClick={() => onPick(suggestion)}
              className={cn('cursor-pointer px-2.5 py-1.5 text-xs', index === active && 'bg-blue-50')}
            >
              <b className="block truncate">
                #{suggestion.name} {suggestion.usageCount}건
              </b>
              <span className="text-muted-foreground">마지막 사용 {formatLastUsed(suggestion.lastUsedAt)}</span>
            </li>
          ))}
        </ul>
      )}
      {answered && suggestions.length === 0 && !message && (
        <p className="mt-1 text-xs text-muted-foreground">일치하는 태그가 없습니다.</p>
      )}
    </div>
  );
}
