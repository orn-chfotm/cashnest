import { describe, expect, it } from 'vitest';
import { MAIN_MENU, findCurrentMenuKey } from './mainMenu';

describe('MAIN_MENU', () => {
  it('has calendar, statistics, settings in order with hrefs', () => {
    expect(MAIN_MENU.map((item) => [item.key, item.label, item.href])).toEqual([
      ['calendar', '캘린더', '/calendar'],
      ['statistics', '통계', '/statistics'],
      ['settings', '설정', '/settings'],
    ]);
  });
});

describe('findCurrentMenuKey (N1)', () => {
  it.each([
    ['/calendar', 'calendar'],
    ['/ledgers', 'calendar'],
    ['/ledgers/123', 'calendar'],
    ['/uploads', 'calendar'],
    ['/uploads/5', 'calendar'],
    ['/statistics', 'statistics'],
    ['/statistics/detail', 'statistics'],
    ['/settings', 'settings'],
    ['/settings/categories/expense', 'settings'],
  ])('maps %s to %s', (pathname, key) => {
    expect(findCurrentMenuKey(pathname)).toBe(key);
  });

  it.each(['/', '/statisticsx', '/settingsx/a', '/calendars', '/ledgersabc', '/login'])(
    'returns null for %s',
    (pathname) => {
      expect(findCurrentMenuKey(pathname)).toBeNull();
    },
  );

  it('ignores the query string and hash', () => {
    expect(findCurrentMenuKey('/ledgers?keyword=a')).toBe('calendar');
    expect(findCurrentMenuKey('/statistics#x')).toBe('statistics');
  });
});
