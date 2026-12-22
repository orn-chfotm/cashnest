import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { DailySummaryItem } from '../types/ledger.types';
import { LedgerMonthGridView } from './LedgerMonthGrid.view';

afterEach(cleanup);

const ITEMS: DailySummaryItem[] = [
  { date: '2026-12-05', income: 50000, expense: 0, count: 1 },
  { date: '2026-12-09', income: 0, expense: 6250, count: 2 },
  { date: '2026-12-10', income: 3200000, expense: 4000, count: 3 },
];

function setup(props: Partial<Parameters<typeof LedgerMonthGridView>[0]> = {}) {
  const onSelect = vi.fn();
  const rendered = render(
    <LedgerMonthGridView
      month="2026-12"
      items={ITEMS}
      today="2026-12-17"
      selectedDate="2026-12-09"
      onSelect={onSelect}
      {...props}
    />,
  );
  return { ...rendered, onSelect };
}

const dayButton = (day: number) => screen.getByRole('button', { name: new RegExp(`^12월 ${day}일`) });

describe('LedgerMonthGridView (H3, H4)', () => {
  it('heads the columns Sunday first (Q13)', () => {
    setup();

    const headers = screen.getAllByRole('columnheader').map((header) => header.textContent);

    expect(headers).toEqual(['일', '월', '화', '수', '목', '금', '토']);
  });

  it('puts two blank cells before the 1st when it is a Tuesday and fills the last week', () => {
    setup();

    const cells = Array.from(document.querySelectorAll('tbody td'));

    expect(cells).toHaveLength(35); // 2 blanks + 31 days + 2 blanks
    expect(cells[0].querySelector('button')).toBeNull();
    expect(cells[1].querySelector('button')).toBeNull();
    expect(cells[2].querySelector('button')).not.toBeNull();
    expect(cells[33].querySelector('button')).toBeNull();
    expect(screen.getAllByRole('button')).toHaveLength(31);
  });

  it('has no blank before the 1st when it is a Sunday (2026-02)', () => {
    setup({ month: '2026-02', items: [], today: '2026-12-17', selectedDate: '2026-02-01' });

    expect(document.querySelectorAll('tbody td')).toHaveLength(28);
    expect(screen.getAllByRole('button')).toHaveLength(28);
  });

  it('shows the signed amounts of a day with transactions on desktop', () => {
    setup();

    const cell = dayButton(10);

    expect(within(cell).getByText('+3,200,000')).toBeTruthy();
    expect(within(cell).getByText('-4,000')).toBeTruthy();
    expect(within(dayButton(9)).getByText('-6,250')).toBeTruthy();
    expect(within(dayButton(9)).queryByText(/^\+/)).toBeNull();
  });

  it('shows income and expense dots only for the side that has an amount on mobile', () => {
    setup();

    expect(dayButton(5).querySelector('[data-dot="income"]')).not.toBeNull();
    expect(dayButton(5).querySelector('[data-dot="expense"]')).toBeNull();
    expect(dayButton(9).querySelector('[data-dot="income"]')).toBeNull();
    expect(dayButton(9).querySelector('[data-dot="expense"]')).not.toBeNull();
    expect(dayButton(10).querySelectorAll('[data-dot]')).toHaveLength(2);
  });

  it('shows neither amount nor dot for a day without a daily-summary item', () => {
    setup();

    const cell = dayButton(11);

    expect(cell.querySelector('[data-dot]')).toBeNull();
    expect(cell.textContent).not.toMatch(/[+\-원]/);
  });

  it('names a day cell with its date and what it holds, for the dots and for the amounts', () => {
    setup();

    expect(dayButton(10).textContent).toContain('12월 10일, 수입 +3,200,000원, 지출 -4,000원');
    expect(dayButton(10).textContent).toContain('수입 있음, 지출 있음');
    expect(screen.getByRole('button', { name: /^12월 5일.*수입 있음/ })).toBeTruthy();
  });

  it('marks only today with aria-current=date', () => {
    setup();

    expect(dayButton(17).getAttribute('aria-current')).toBe('date');
    expect(dayButton(16).getAttribute('aria-current')).toBeNull();
  });

  it('marks no day as today in another month', () => {
    setup({ month: '2027-01', items: [], selectedDate: '2027-01-01' });

    expect(document.querySelector('[aria-current="date"]')).toBeNull();
  });

  it('marks only the selected date as pressed', () => {
    setup();

    expect(dayButton(9).getAttribute('aria-pressed')).toBe('true');
    expect(dayButton(10).getAttribute('aria-pressed')).toBe('false');
    expect(document.querySelectorAll('[aria-pressed="true"]')).toHaveLength(1);
  });

  it('reports the clicked date', () => {
    const { onSelect } = setup();

    fireEvent.click(dayButton(20));

    expect(onSelect).toHaveBeenCalledWith('2026-12-20');
  });
});
