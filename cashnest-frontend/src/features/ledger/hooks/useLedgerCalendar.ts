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

// Home calendar behaviour that is not layout: moving the month and the date through the url (H5), the
// create/edit popup (H7), the saved-location toast (F6, F12) and the reset key of the extra list pages (H6).
// The popup itself runs router.refresh() after a save or delete.
export function useLedgerCalendar({ query, today }: UseLedgerCalendarOptions) {
  const router = useRouter();
  const [popup, setPopup] = useState<{ open: boolean; target: PopupTarget }>({
    open: false,
    target: { mode: 'create' },
  });
  const [toast, setToast] = useState<SavedToast | null>(null);
  const [listVersion, setListVersion] = useState(0);

  // A month move is a history entry (the back button returns to the previous month), a date pick is not (H5, C1)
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
