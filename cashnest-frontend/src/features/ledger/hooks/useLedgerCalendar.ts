'use client';

import { useRouter } from 'next/navigation';
import { useState } from 'react';
import { moveMonth, toCalendarHref } from '../lib/calendar';
import { getSavedToast, type SavedToast } from '../lib/savedToast';
import type { CalendarQuery, LedgerResponse } from '../types/ledger.types';

type PopupTarget = { mode: 'create' } | { mode: 'edit'; ledger: LedgerResponse };

interface UseLedgerCalendarOptions {
  query: CalendarQuery;
  today: string;
}

// 레이아웃이 아닌 홈 캘린더의 동작: url로 월과 날짜 이동(H5), 등록·수정 팝업(H7),
// 저장 위치 토스트(F6, F12), 추가 목록 페이지의 reset key(H6).
// 팝업 자체가 저장이나 삭제 뒤에 `router.refresh()`를 실행한다.
export function useLedgerCalendar({ query, today }: UseLedgerCalendarOptions) {
  const router = useRouter();
  const [popup, setPopup] = useState<{ open: boolean; target: PopupTarget }>({
    open: false,
    target: { mode: 'create' },
  });
  const [toast, setToast] = useState<SavedToast | null>(null);
  const [listVersion, setListVersion] = useState(0);

  // 월 이동은 history 항목이 되고(뒤로 가기 버튼이 이전 월로 돌아간다), 날짜 선택은 되지 않는다 (H5, C1)
  const goToMonth = (delta: -1 | 1) => {
    const moved = moveMonth(query.month, delta, today);
    if (moved) {
      router.push(toCalendarHref(moved));
    }
  };
  const goToToday = () => router.push('/calendar');
  const selectDate = (date: string) => {
    if (date !== query.date) {
      router.replace(toCalendarHref({ month: query.month, date }), { scroll: false });
    }
  };

  return {
    popup,
    toast,
    listVersion,
    goToMonth,
    goToToday,
    selectDate,
    openCreate: () => setPopup({ open: true, target: { mode: 'create' } }),
    openEdit: (ledger: LedgerResponse) => setPopup({ open: true, target: { mode: 'edit', ledger } }),
    setPopupOpen: (open: boolean) => setPopup((current) => ({ ...current, open })),
    onSaved: (saved: LedgerResponse) => {
      setToast(getSavedToast(saved.ledgerDate, query.date));
      setListVersion((version) => version + 1);
    },
    onDeleted: () => setListVersion((version) => version + 1),
    closeToast: () => setToast(null),
  };
}
