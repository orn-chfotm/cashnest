import { toCalendarHref } from './calendar';
import { formatKoreanDate } from './seoulDate';

export interface SavedToast {
  message: string;
  actionLabel: string;
  href: string;
}

// 저장 뒤 홈에 보여주는 토스트. 선택한 날짜와 같은 날짜면 토스트가 없다 (F6, F12).
// 선택한 날짜와 연도가 다르면 연도를 함께 보여준다.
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
