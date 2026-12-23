// 날짜는 YYYY-MM-DD / YYYY-MM 문자열이다. Asia/Seoul은 DST가 없어(UTC+9 고정) "오늘"
// 계산에 라이브러리가 필요 없고, UTC 서버와 브라우저에서 결과가 같다.
const KST_OFFSET_MS = 9 * 60 * 60 * 1000;
const WEEKDAY_LABELS = ['일', '월', '화', '수', '목', '금', '토'];
const DATE_PATTERN = /^(\d{4})-(\d{2})-(\d{2})$/;

export function getSeoulToday(now: Date = new Date()): string {
  return new Date(now.getTime() + KST_OFFSET_MS).toISOString().slice(0, 10);
}

export function getSeoulMonth(now: Date = new Date()): string {
  return getSeoulToday(now).slice(0, 7);
}

export function isValidDate(value: string): boolean {
  const match = DATE_PATTERN.exec(value);
  if (!match) {
    return false;
  }
  const [year, month, day] = [Number(match[1]), Number(match[2]), Number(match[3])];
  const date = new Date(Date.UTC(year, month - 1, day));
  return date.getUTCFullYear() === year && date.getUTCMonth() === month - 1 && date.getUTCDate() === day;
}

export function daysInMonth(month: string): number {
  const [year, monthNumber] = month.split('-').map(Number);
  return new Date(Date.UTC(year, monthNumber, 0)).getUTCDate();
}

// 일요일 = 0
export function weekdayOf(date: string): number {
  const [year, month, day] = date.split('-').map(Number);
  return new Date(Date.UTC(year, month - 1, day)).getUTCDay();
}

export function formatKoreanDate(date: string, options: { withYear?: boolean } = {}): string {
  const [year, month, day] = date.split('-').map(Number);
  const monthDay = `${month}월 ${day}일`;
  return options.withYear ? `${year}년 ${monthDay}` : monthDay;
}

export function formatDateHeading(date: string): string {
  return `${formatKoreanDate(date)} (${WEEKDAY_LABELS[weekdayOf(date)]})`;
}

// ISO-8601 UTC 시각 -> Asia/Seoul 기준 '12월 14일 12:30'
export function formatLastUsed(instant: string): string {
  const kst = new Date(new Date(instant).getTime() + KST_OFFSET_MS).toISOString();
  const time = kst.slice(11, 16);
  return `${formatKoreanDate(kst.slice(0, 10))} ${time}`;
}
