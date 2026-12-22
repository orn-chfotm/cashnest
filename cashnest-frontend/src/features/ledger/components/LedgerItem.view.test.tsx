import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { LedgerResponse } from '../types/ledger.types';
import { LedgerItemView } from './LedgerItem.view';

const EXPENSE: LedgerResponse = {
  id: 10,
  type: 'EXPENSE',
  amount: 12000,
  ledgerDate: '2026-12-09',
  categoryId: 1,
  categoryName: '식비',
  categoryColor: '#F97316',
  categoryIcon: 'UTENSILS',
  memo: '정심 회사 근처',
  paymentMethod: '카드',
  tags: [
    { id: 1, name: '점심' },
    { id: 2, name: '회사' },
  ],
};
const INCOME: LedgerResponse = {
  ...EXPENSE,
  id: 11,
  type: 'INCOME',
  amount: 3200000,
  categoryName: '월급',
  categoryColor: '#22C55E',
  categoryIcon: 'WALLET',
  memo: null,
  tags: [],
};

afterEach(cleanup);

describe('LedgerItemView (V3)', () => {
  it('is a button that shows category name, signed amount with commas, memo and tags', () => {
    render(<LedgerItemView ledger={EXPENSE} onSelect={vi.fn()} />);

    const item = screen.getByRole('button');
    expect(item.textContent).toContain('식비');
    expect(item.textContent).toContain('-12,000원');
    expect(item.textContent).toContain('정심 회사 근처');
    expect(item.textContent).toContain('#점심');
    expect(item.textContent).toContain('#회사');
  });

  it('shows an income with + and no memo or tag text when they are empty', () => {
    render(<LedgerItemView ledger={INCOME} onSelect={vi.fn()} />);

    const item = screen.getByRole('button');
    expect(item.textContent).toContain('+3,200,000원');
    expect(item.textContent).not.toContain('#');
  });

  it('colors an expense red and an income green', () => {
    const { rerender } = render(<LedgerItemView ledger={EXPENSE} onSelect={vi.fn()} />);
    expect(screen.getByText('-12,000원').className).toMatch(/text-red-/);

    rerender(<LedgerItemView ledger={INCOME} onSelect={vi.fn()} />);
    expect(screen.getByText('+3,200,000원').className).toMatch(/text-green-/);
  });

  it('calls onSelect with the ledger when pressed', () => {
    const onSelect = vi.fn();
    render(<LedgerItemView ledger={EXPENSE} onSelect={onSelect} />);

    fireEvent.click(screen.getByRole('button'));

    expect(onSelect).toHaveBeenCalledTimes(1);
    expect(onSelect).toHaveBeenCalledWith(EXPENSE);
  });

  it('renders the same content in the card and row variants', () => {
    const { rerender } = render(<LedgerItemView ledger={EXPENSE} variant="card" onSelect={vi.fn()} />);
    const card = screen.getByRole('button').textContent;

    rerender(<LedgerItemView ledger={EXPENSE} variant="row" onSelect={vi.fn()} />);

    expect(screen.getByRole('button').textContent).toBe(card);
  });

  it('hides the decorative category icon from assistive technology', () => {
    const { container } = render(<LedgerItemView ledger={EXPENSE} onSelect={vi.fn()} />);

    expect(container.querySelector('[aria-hidden="true"]')).not.toBeNull();
  });
});
