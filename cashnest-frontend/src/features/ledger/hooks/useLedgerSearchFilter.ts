'use client';

import { useRouter } from 'next/navigation';
import { useState } from 'react';
import { toSearchHref, toSearchQuery } from '../lib/ledgerSearch';
import type { CategoryOption, LedgerSearch, LedgerType } from '../types/ledger.types';

// 필터의 태그: url에는 id만 있으므로 결과나 선택이 알려 주기 전까지 이름은 null이다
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

// 필터 패널의 입력 상태. url(조건)은 검색할 때만 바뀐다(V6): 입력만으로는 조회하지 않는다.
export function useLedgerSearchFilter(condition: LedgerSearch, categories: CategoryOption[], tagName?: string) {
  const router = useRouter();
  const [values, setValues] = useState(() => fromCondition(condition, tagName, null));

  // url이 바뀌면(검색, 페이지 링크, 뒤로 가기) 입력이 그에 따른다
  const key = toSearchQuery(condition);
  const [syncedKey, setSyncedKey] = useState(key);
  if (key !== syncedKey) {
    setSyncedKey(key);
    setValues((previous) => fromCondition(condition, tagName, previous.tag));
  }

  const setField = (field: 'from' | 'to' | 'categoryId' | 'keyword', value: string) =>
    setValues((previous) => ({ ...previous, [field]: value }));

  // 다른 유형의 카테고리는 맞을 수 없으므로 버린다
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
