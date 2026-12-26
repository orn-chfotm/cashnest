import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import type { TrendBar } from '../types/statistics.types';
import { TrendPanelView } from './TrendPanel.view';

afterEach(cleanup);

const bars: TrendBar[] = [
  { yearMonth: '2026-11', label: '11월', income: 3200000, expense: 1020000 },
  { yearMonth: '2026-12', label: '12월', income: 3250000, expense: 1284500 },
];
const hrefs = {
  6: '/statistics?month=2026-12&months=6&tab=trend',
  12: '/statistics?month=2026-12&months=12&tab=trend',
};

describe('TrendPanelView', () => {
  it('기간 전환 링크는 선택된 쪽만 aria-current로 알린다 (V12)', () => {
    render(<TrendPanelView bars={bars} baseMonth="2026-12" months={6} periodHrefs={hrefs} />);

    const six = screen.getByRole('link', { name: '6개월' });
    const twelve = screen.getByRole('link', { name: '12개월' });
    expect(six.getAttribute('aria-current')).toBe('true');
    expect(twelve.getAttribute('aria-current')).toBeNull();
    expect(twelve.getAttribute('href')).toBe(hrefs[12]);
  });

  it('12개월이 선택되면 12개월 링크가 aria-current다', () => {
    render(<TrendPanelView bars={bars} baseMonth="2026-12" months={12} periodHrefs={hrefs} />);

    expect(screen.getByRole('link', { name: '12개월' }).getAttribute('aria-current')).toBe('true');
    expect(screen.getByRole('link', { name: '6개월' }).getAttribute('aria-current')).toBeNull();
  });

  it('표로 보기를 누르면 같은 값을 표로 보여 주고 누름 상태를 알린다 (V7)', () => {
    render(<TrendPanelView bars={bars} baseMonth="2026-12" months={6} periodHrefs={hrefs} />);

    const toggle = screen.getByRole('button', { name: '표로 보기' });
    expect(toggle.getAttribute('aria-pressed')).toBe('false');
    expect(screen.queryByRole('table')).toBeNull();

    fireEvent.click(toggle);

    expect(toggle.getAttribute('aria-pressed')).toBe('true');
    const table = screen.getByRole('table');
    const rows = within(table).getAllByRole('row');
    expect(rows).toHaveLength(3); // 머리글 + 2개월
    expect(within(rows[2]).getByText('12월')).toBeTruthy();
    expect(within(rows[2]).getByText('3,250,000원')).toBeTruthy();
    expect(within(rows[2]).getByText('1,284,500원')).toBeTruthy();
  });

  it('0원인 달도 표에 나온다 (V4)', () => {
    const empty: TrendBar[] = [{ yearMonth: '2026-12', label: '12월', income: 0, expense: 0 }];
    render(<TrendPanelView bars={empty} baseMonth="2026-12" months={6} periodHrefs={hrefs} />);

    fireEvent.click(screen.getByRole('button', { name: '표로 보기' }));

    expect(within(screen.getByRole('table')).getAllByText('0원')).toHaveLength(2);
  });
});
