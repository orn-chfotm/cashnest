'use client';

import { useRouter } from 'next/navigation';
import { useState } from 'react';
import { toSearchHref, toSearchQuery } from '../lib/ledgerSearch';
import type { CategoryOption, LedgerSearch, LedgerType } from '../types/ledger.types';

// The tag of the filter: the url only has the id, so the name is null until a result or a pick tells it
export interface FilterTag {
  id: number;
  name: string | null;
}

export interface FilterValues {
  from: string;
  to: string;
  type: LedgerType | '';
  categoryId: string;
  keyword: string;
  tag: FilterTag | null;
}

const EMPTY: FilterValues = { from: '', to: '', type: '', categoryId: '', keyword: '', tag: null };

function fromCondition(condition: LedgerSearch, tagName: string | undefined, previous: FilterTag | null): FilterValues {
  const tagId = condition.tagId;
  return {
    from: condition.from ?? '',
    to: condition.to ?? '',
    type: condition.type ?? '',
    categoryId: condition.categoryId ? String(condition.categoryId) : '',
    keyword: condition.keyword ?? '',
    tag: tagId ? { id: tagId, name: tagName ?? (previous?.id === tagId ? previous.name : null) } : null,
  };
}

// The input state of the filter panel. The url (condition) changes only on search (V6): inputs never query.
export function useLedgerSearchFilter(condition: LedgerSearch, categories: CategoryOption[], tagName?: string) {
  const router = useRouter();
  const [values, setValues] = useState(() => fromCondition(condition, tagName, null));

  // The url changed (search, page link, back): the inputs follow it
  const key = toSearchQuery(condition);
  const [syncedKey, setSyncedKey] = useState(key);
  if (key !== syncedKey) {
    setSyncedKey(key);
    setValues((previous) => fromCondition(condition, tagName, previous.tag));
  }

  const setField = (field: 'from' | 'to' | 'categoryId' | 'keyword', value: string) =>
    setValues((previous) => ({ ...previous, [field]: value }));

  // A category of the other type cannot match: drop it
  const selectType = (type: LedgerType | '') =>
    setValues((previous) => {
      const category = categories.find((item) => String(item.id) === previous.categoryId);
      const keep = !type || !category || category.type === type;
      return { ...previous, type, categoryId: keep ? previous.categoryId : '' };
    });

  const setTag = (tag: FilterTag | null) => setValues((previous) => ({ ...previous, tag }));

  const submit = () => {
    router.push(
      toSearchHref({
        page: 0,
        from: values.from || undefined,
        to: values.to || undefined,
        type: values.type || undefined,
        categoryId: values.categoryId ? Number(values.categoryId) : undefined,
        tagId: values.tag?.id,
        keyword: values.keyword.trim() || undefined,
      }),
    );
  };

  const reset = () => {
    setValues(EMPTY);
    router.push('/ledgers');
  };

  const visibleCategories = values.type ? categories.filter((item) => item.type === values.type) : categories;

  return { values, visibleCategories, setField, selectType, setTag, submit, reset };
}

export type LedgerSearchFilter = ReturnType<typeof useLedgerSearchFilter>;
