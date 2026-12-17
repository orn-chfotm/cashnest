import { toCalendarHref } from './calendar';
import { formatKoreanDate } from './seoulDate';

export interface SavedToast {
  message: string;
  actionLabel: string;
  href: string;
}

// Toast shown on the home after a save. Same date as the selected one: no toast (F6, F12).
// The year is shown when it differs from the selected date's year.
export function getSavedToast(savedDate: string, selectedDate: string): SavedToast | null {
  if (savedDate === selectedDate) {
    return null;
  }
  const withYear = savedDate.slice(0, 4) !== selectedDate.slice(0, 4);
  return {
    message: `${formatKoreanDate(savedDate, { withYear })}에 저장했습니다`,
    actionLabel: '보기',
    href: toCalendarHref({ month: savedDate.slice(0, 7), date: savedDate }),
  };
}
