import { describe, expect, it } from 'vitest';
import {
  daysInMonth,
  formatDateHeading,
  formatKoreanDate,
  formatLastUsed,
  getSeoulMonth,
  getSeoulToday,
  isValidDate,
  weekdayOf,
} from './seoulDate';

describe('getSeoulToday (F7, H3)', () => {
  it('is still the previous day at UTC 14:59:59 (KST 23:59:59)', () => {
    expect(getSeoulToday(new Date('2026-12-16T14:59:59Z'))).toBe('2026-12-16');
  });

  it('becomes the next day at UTC 15:00:00 (KST 00:00:00)', () => {
    expect(getSeoulToday(new Date('2026-12-16T15:00:00Z'))).toBe('2026-12-17');
  });

  it('rolls over the year at the KST midnight of New Year', () => {
    expect(getSeoulToday(new Date('2026-12-31T14:59:59Z'))).toBe('2026-12-31');
    expect(getSeoulToday(new Date('2026-12-31T15:00:00Z'))).toBe('2027-01-01');
  });

  it('rolls over the month at the KST midnight of a month end', () => {
    expect(getSeoulToday(new Date('2026-11-30T15:00:00Z'))).toBe('2026-12-01');
  });
});

describe('getSeoulMonth', () => {
  it('follows the Asia/Seoul date, not UTC', () => {
    expect(getSeoulMonth(new Date('2026-11-30T14:59:59Z'))).toBe('2026-11');
    expect(getSeoulMonth(new Date('2026-11-30T15:00:00Z'))).toBe('2026-12');
  });
});

describe('daysInMonth, weekdayOf, isValidDate', () => {
  it('returns the last day of the month including leap years', () => {
    expect(daysInMonth('2026-12')).toBe(31);
    expect(daysInMonth('2026-04')).toBe(30);
    expect(daysInMonth('2026-02')).toBe(28);
    expect(daysInMonth('2028-02')).toBe(29);
  });

  it('returns the weekday number with Sunday = 0', () => {
    expect(weekdayOf('2026-12-01')).toBe(2);
    expect(weekdayOf('2026-02-01')).toBe(0);
    expect(weekdayOf('2026-12-12')).toBe(6);
  });

  it('accepts only real calendar dates in YYYY-MM-DD form', () => {
    expect(isValidDate('2026-02-28')).toBe(true);
    expect(isValidDate('2028-02-29')).toBe(true);
    expect(isValidDate('2026-02-29')).toBe(false);
    expect(isValidDate('2026-11-31')).toBe(false);
    expect(isValidDate('2026-11-5')).toBe(false);
    expect(isValidDate('abc')).toBe(false);
  });
});

describe('date labels', () => {
  it('formats a month and day, with the year only when requested', () => {
    expect(formatKoreanDate('2026-12-20')).toBe('12월 20일');
    expect(formatKoreanDate('2027-01-05', { withYear: true })).toBe('2027년 1월 5일');
  });

  it('formats a group heading with the weekday', () => {
    expect(formatDateHeading('2026-12-14')).toBe('12월 14일 (월)');
    expect(formatDateHeading('2026-12-13')).toBe('12월 13일 (일)');
    expect(formatDateHeading('2026-12-12')).toBe('12월 12일 (토)');
  });

  it('formats the last-used instant in Asia/Seoul', () => {
    expect(formatLastUsed('2026-12-14T03:30:00Z')).toBe('12월 14일 12:30');
    expect(formatLastUsed('2026-12-14T16:05:00Z')).toBe('12월 15일 01:05');
  });
});
