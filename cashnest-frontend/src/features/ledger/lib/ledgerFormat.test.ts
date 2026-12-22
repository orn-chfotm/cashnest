import { describe, expect, it } from 'vitest';
import { formatSignedWon, formatWon } from './ledgerFormat';

describe('formatWon', () => {
  it.each([
    [0, '0원'],
    [999, '999원'],
    [1000, '1,000원'],
    [12000, '12,000원'],
    [3250000, '3,250,000원'],
    [10000000000, '10,000,000,000원'],
  ])('formats %i as %s', (amount, expected) => {
    expect(formatWon(amount)).toBe(expected);
  });
});

describe('formatSignedWon', () => {
  it('puts - before an expense and + before an income', () => {
    expect(formatSignedWon('EXPENSE', 12000)).toBe('-12,000원');
    expect(formatSignedWon('INCOME', 3200000)).toBe('+3,200,000원');
  });
});
