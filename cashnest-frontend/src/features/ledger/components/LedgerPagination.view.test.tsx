import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { LedgerPaginationView } from './LedgerPagination.view';

afterEach(cleanup);

describe('LedgerPaginationView (V2)', () => {
  it('shows 1-based numbers and marks the current page (url page is 0-based)', () => {
    render(<LedgerPaginationView condition={{ page: 1, keyword: 'a' }} totalPages={3} />);

    expect(screen.getByRole('link', { name: '2' }).getAttribute('aria-current')).toBe('page');
    expect(screen.getByRole('link', { name: '1' }).getAttribute('aria-current')).toBeNull();
    expect(screen.getByRole('link', { name: '1' }).getAttribute('href')).toBe('/ledgers?keyword=a');
    expect(screen.getByRole('link', { name: '3' }).getAttribute('href')).toBe('/ledgers?keyword=a&page=2');
  });

  it('links previous and next with the filters kept', () => {
    render(<LedgerPaginationView condition={{ page: 1, type: 'EXPENSE' }} totalPages={3} />);

    expect(screen.getByRole('link', { name: '이전 페이지' }).getAttribute('href')).toBe('/ledgers?type=EXPENSE');
    expect(screen.getByRole('link', { name: '다음 페이지' }).getAttribute('href')).toBe(
      '/ledgers?type=EXPENSE&page=2',
    );
  });

  it('disables previous on the first page', () => {
    render(<LedgerPaginationView condition={{ page: 0 }} totalPages={3} />);

    expect(screen.queryByRole('link', { name: '이전 페이지' })).toBeNull();
    expect(screen.getByLabelText('이전 페이지').getAttribute('aria-disabled')).toBe('true');
    expect(screen.getByRole('link', { name: '다음 페이지' })).toBeTruthy();
  });

  it('disables next on the last page', () => {
    render(<LedgerPaginationView condition={{ page: 2 }} totalPages={3} />);

    expect(screen.queryByRole('link', { name: '다음 페이지' })).toBeNull();
    expect(screen.getByLabelText('다음 페이지').getAttribute('aria-disabled')).toBe('true');
  });

  it('renders nothing for a single page or none', () => {
    const { container, rerender } = render(<LedgerPaginationView condition={{ page: 0 }} totalPages={1} />);
    expect(container.textContent).toBe('');

    rerender(<LedgerPaginationView condition={{ page: 0 }} totalPages={0} />);
    expect(container.textContent).toBe('');
  });

  it('shortens a long range with first, last, neighbours and ellipses', () => {
    render(<LedgerPaginationView condition={{ page: 9 }} totalPages={20} />);

    const labels = screen.getAllByRole('link').map((link) => link.textContent);
    expect(labels).toContain('1');
    expect(labels).toContain('9');
    expect(labels).toContain('10');
    expect(labels).toContain('11');
    expect(labels).toContain('20');
    expect(labels).not.toContain('5');
    expect(screen.getAllByText('…').length).toBe(2);
  });
});
