import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { LedgerTypeToggleView } from './LedgerTypeToggle.view';

afterEach(cleanup);

describe('LedgerTypeToggleView (F2, R26)', () => {
  it('is a radiogroup named 거래 유형 with 지출 and 수입 radios that carry the selection', () => {
    render(<LedgerTypeToggleView value="EXPENSE" onChange={vi.fn()} />);

    expect(screen.getByRole('radiogroup', { name: '거래 유형' })).toBeTruthy();
    expect(screen.getByRole('radio', { name: '지출' }).getAttribute('aria-checked')).toBe('true');
    expect(screen.getByRole('radio', { name: '수입' }).getAttribute('aria-checked')).toBe('false');
  });

  it('reflects an income value', () => {
    render(<LedgerTypeToggleView value="INCOME" onChange={vi.fn()} />);

    expect(screen.getByRole('radio', { name: '수입' }).getAttribute('aria-checked')).toBe('true');
    expect(screen.getByRole('radio', { name: '지출' }).getAttribute('aria-checked')).toBe('false');
  });

  it('keeps only the checked radio in the tab order (roving tabindex)', () => {
    render(<LedgerTypeToggleView value="EXPENSE" onChange={vi.fn()} />);

    expect(screen.getByRole('radio', { name: '지출' }).getAttribute('tabindex')).toBe('0');
    expect(screen.getByRole('radio', { name: '수입' }).getAttribute('tabindex')).toBe('-1');
  });

  it('changes the type when a radio is pressed', () => {
    const onChange = vi.fn();
    render(<LedgerTypeToggleView value="EXPENSE" onChange={onChange} />);

    fireEvent.click(screen.getByRole('radio', { name: '수입' }));

    expect(onChange).toHaveBeenCalledWith('INCOME');
  });

  it.each(['ArrowRight', 'ArrowDown'])('moves to 수입 with %s from 지출', (key) => {
    const onChange = vi.fn();
    render(<LedgerTypeToggleView value="EXPENSE" onChange={onChange} />);

    fireEvent.keyDown(screen.getByRole('radio', { name: '지출' }), { key });

    expect(onChange).toHaveBeenCalledWith('INCOME');
  });

  it.each(['ArrowLeft', 'ArrowUp'])('moves to 지출 with %s from 수입', (key) => {
    const onChange = vi.fn();
    render(<LedgerTypeToggleView value="INCOME" onChange={onChange} />);

    fireEvent.keyDown(screen.getByRole('radio', { name: '수입' }), { key });

    expect(onChange).toHaveBeenCalledWith('EXPENSE');
  });

  it('moves focus to the newly selected radio on an arrow key', () => {
    const { rerender } = render(<LedgerTypeToggleView value="EXPENSE" onChange={vi.fn()} />);
    const expense = screen.getByRole('radio', { name: '지출' });
    expense.focus();

    fireEvent.keyDown(expense, { key: 'ArrowRight' });
    rerender(<LedgerTypeToggleView value="INCOME" onChange={vi.fn()} />);

    expect(document.activeElement).toBe(screen.getByRole('radio', { name: '수입' }));
  });
});
