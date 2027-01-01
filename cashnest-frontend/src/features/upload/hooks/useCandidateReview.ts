'use client';

import { useCallback, useEffect, useMemo, useState } from 'react';
import { formatCount } from '../lib/candidateFormat';
import { groupCandidates, type CandidateFilter, type CandidateView } from '../lib/candidateList';
import {
  assignCategory,
  deriveCandidate,
  isCandidateDirty,
  isSameValues,
  toCandidateRow,
  type CandidateItem,
  type CandidateRow,
  type CandidateServerError,
  type CandidateValidator,
  type CandidateValues,
} from '../lib/candidateRows';
import type { Candidate, UploadCategoryOption, UploadLedgerType } from '../types/upload.types';

export const CANDIDATE_PAGE_SIZE = 50;
const NOTICE_MILLIS = 2200;

export type CandidatePopupAction = 'apply' | 'include' | 'exclude';

interface Notice {
  message: string;
  // 일괄 지정 직전의 값. 있으면 '되돌리기'를 보인다
  undo?: { rowNumber: number; type: CandidateValues['type']; categoryId: string }[];
}

interface Editing {
  rowNumber: number;
  draft: CandidateValues;
}

/** 후보 확인 화면의 상태. 고친 값과 뺀 행은 여기에만 있고 행은 `rowNumber`로 구별한다. */
export function useCandidateReview(
  candidates: Candidate[],
  categories: UploadCategoryOption[],
  validate: CandidateValidator,
) {
  const [rows, setRows] = useState(() => candidates.map(toCandidateRow));
  const [view, setView] = useState<CandidateView>('date');
  const [filter, setFilter] = useState<CandidateFilter>('all');
  const [selected, setSelected] = useState<ReadonlySet<number>>(() => new Set());
  const [openGroups, setOpenGroups] = useState<ReadonlySet<string>>(() => new Set(['need', 'none']));
  const [shown, setShown] = useState<Record<string, number>>({});
  const [editing, setEditing] = useState<Editing | null>(null);
  const [notice, setNotice] = useState<Notice | null>(null);

  useEffect(() => {
    if (!notice || notice.undo) {
      return; // '되돌리기'는 다음 변경까지 남긴다
    }
    const timer = window.setTimeout(() => setNotice(null), NOTICE_MILLIS);
    return () => window.clearTimeout(timer);
  }, [notice]);

  // 바뀌지 않은 행은 같은 객체를 돌려줘 1,000행에서도 바뀐 행만 다시 그린다
  const derive = useMemo(() => {
    const cache = new WeakMap<CandidateRow, CandidateItem>();
    return (row: CandidateRow) => {
      const found = cache.get(row) ?? deriveCandidate(row, categories, validate);
      cache.set(row, found);
      return found;
    };
  }, [categories, validate]);
  const items = useMemo(() => rows.map(derive), [rows, derive]);
  const groups = useMemo(() => groupCandidates(items, view, filter, categories), [items, view, filter, categories]);
  const order = useMemo(() => groups.flatMap((group) => group.items), [groups]);
  const selectedItems = useMemo(() => items.filter((item) => selected.has(item.row.rowNumber)), [items, selected]);

  const editingRow = editing ? rows.find((row) => row.rowNumber === editing.rowNumber) : undefined;
  const popup =
    editing && editingRow
      ? {
          original: derive(editingRow),
          item: deriveCandidate({ ...editingRow, values: editing.draft }, categories, validate),
          position: order.findIndex((item) => item.row.rowNumber === editing.rowNumber),
          total: order.length,
        }
      : null;

  const updateRows = (targets: ReadonlySet<number>, change: (row: CandidateRow) => CandidateRow) =>
    setRows((current) => current.map((row) => (targets.has(row.rowNumber) ? change(row) : row)));

  const toggle = useCallback((rowNumbers: number[], on: boolean) => {
    setSelected((current) => {
      const next = new Set(current);
      rowNumbers.forEach((rowNumber) => (on ? next.add(rowNumber) : next.delete(rowNumber)));
      return next;
    });
  }, []);

  const openRow = useCallback((row: CandidateRow) => {
    setEditing({ rowNumber: row.rowNumber, draft: row.values });
  }, []);

  const setDraft = (draft: CandidateValues) => {
    setEditing((current) => (current ? { ...current, draft } : current));
  };

  const commitDraft = (change: (row: CandidateRow) => CandidateRow = (row) => row) => {
    if (!editing) return;
    updateRows(new Set([editing.rowNumber]), (row) => {
      const edited = isSameValues(row.values, editing.draft) ? row : { ...row, values: editing.draft };
      return change(edited);
    });
  };

  const movePopup = (offset: number) => {
    const target = popup ? order[popup.position + offset] : undefined;
    if (!target) return;
    if (popup && !isSameValues(popup.original.row.values, popup.item.row.values)) {
      commitDraft();
      setNotice(null); // 바뀐 값이 있을 때만 '되돌리기'를 지운다
    }
    openRow(target.row);
  };

  const actOnPopup = (action: CandidatePopupAction) => {
    if (!popup) return;
    const { original, item, position } = popup;
    const excluded = action === 'exclude';
    const decided = excluded || item.row.duplicate !== null;
    const next = position < 0 ? undefined : order[position + 1];
    commitDraft((row) =>
      row.excluded === excluded && row.decided === decided ? row : { ...row, excluded, decided },
    );
    setNotice({
      message: excluded
        ? '저장에서 뺐습니다'
        : item.errors.length > 0
          ? '아직 오류가 남아 저장에서 빠집니다'
          : item.categoryMissing
            ? '적용했습니다. 카테고리를 골라야 저장됩니다'
            : '적용했습니다',
    });
    // 확인 필요 행을 처리하면 다음 확인 필요 행으로 넘어간다
    if (original.needsCheck && next?.needsCheck) {
      openRow(next.row);
    } else {
      setEditing(null);
    }
  };

  const assignSelected = (category: UploadCategoryOption, type: UploadLedgerType | '') => {
    const targets = selectedItems.filter((item) => item.row.values.type === type).map((item) => item.row);
    const numbers = new Set(targets.map((row) => row.rowNumber));
    updateRows(numbers, (row) => assignCategory(row, category));
    toggle([...numbers], false);
    setNotice({
      message: `${formatCount(targets.length)}건을 '${category.name}'(으)로 지정했습니다`,
      undo: targets.map(({ rowNumber, values }) => ({ rowNumber, type: values.type, categoryId: values.categoryId })),
    });
  };

  const undoAssign = () => {
    const before = new Map(notice?.undo?.map((entry) => [entry.rowNumber, entry]));
    updateRows(new Set(before.keys()), (row) => {
      const { type, categoryId } = before.get(row.rowNumber)!;
      return { ...row, values: { ...row.values, type, categoryId } };
    });
    setNotice(null);
  };

  const excludeSelected = (excluded: boolean) => {
    updateRows(selected, (row) => (row.excluded === excluded ? row : { ...row, excluded, decided: false }));
    setNotice({ message: `${formatCount(selected.size)}건을 ${excluded ? '뺐습니다' : '다시 넣었습니다'}` });
    setSelected(new Set());
  };

  const addSaveErrors = (byRow: Map<number, CandidateServerError[]>) => {
    updateRows(new Set(byRow.keys()), (row) => {
      const added = byRow.get(row.rowNumber)!;
      const kept = row.saveErrors.filter((error) => !added.some((other) => other.field === error.field));
      return { ...row, saveErrors: [...kept, ...added] };
    });
    setNotice(null);
  };

  return {
    items,
    groups,
    order,
    view,
    filter,
    selected,
    selectedItems,
    openGroups,
    shown,
    popup,
    notice,
    dirty: isCandidateDirty(rows) || (popup !== null && !isSameValues(popup.original.row.values, popup.item.row.values)),
    setView,
    changeFilter: (next: CandidateFilter) => {
      setFilter(next);
      setSelected(new Set());
    },
    toggle,
    clearSelection: () => setSelected(new Set()),
    toggleGroup: (key: string) =>
      setOpenGroups((current) => {
        const next = new Set(current);
        if (!next.delete(key)) next.add(key);
        return next;
      }),
    showMore: (key: string) =>
      setShown((current) => ({ ...current, [key]: (current[key] ?? CANDIDATE_PAGE_SIZE) + CANDIDATE_PAGE_SIZE })),
    openRow,
    closePopup: () => setEditing(null),
    setDraft,
    movePopup,
    actOnPopup,
    assignSelected,
    undoAssign,
    excludeSelected,
    addSaveErrors,
  };
}

export type CandidateReview = ReturnType<typeof useCandidateReview>;
