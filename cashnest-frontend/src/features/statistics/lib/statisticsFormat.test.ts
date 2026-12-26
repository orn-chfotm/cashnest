import { describe, expect, it } from 'vitest';
import { formatBalance, formatChangeRate, formatDiff, formatRatio, formatWon, getChangeKind } from './statisticsFormat';

describe('formatWon', () => {
  it('uses thousand separators and 원 like the calendar', () => {
    expect(formatWon(0)).toBe('0원');
    expect(formatWon(999)).toBe('999원');
    expect(formatWon(12000)).toBe('12,000원');
    expect(formatWon(3200000)).toBe('3,200,000원');
  });
});

describe('formatBalance', () => {
  it('puts a minus sign on a negative balance', () => {
    expect(formatBalance(-1300000)).toBe('-1,300,000원');
  });

  it('shows no sign for zero and positive balances', () => {
    expect(formatBalance(0)).toBe('0원');
    expect(formatBalance(1300000)).toBe('1,300,000원');
  });
});

describe('formatRatio', () => {
  it('shows the BE value with one decimal and %', () => {
    expect(formatRatio(23.5)).toBe('23.5%');
    expect(formatRatio(100)).toBe('100.0%');
    expect(formatRatio(0.1)).toBe('0.1%');
  });
});

describe('formatDiff / getChangeKind', () => {
  it('adds a sign by direction', () => {
    expect(formatDiff(100000)).toBe('+100,000원');
    expect(formatDiff(-50000)).toBe('-50,000원');
    expect(formatDiff(0)).toBe('0원');
  });

  it('classifies increase, decrease and same', () => {
    expect(getChangeKind(1)).toBe('increase');
    expect(getChangeKind(-1)).toBe('decrease');
    expect(getChangeKind(0)).toBe('same');
  });
});

describe('formatChangeRate', () => {
  it('shows 신규 for null', () => {
    expect(formatChangeRate(null)).toBe('신규');
  });

  it('shows signed percent with one decimal', () => {
    expect(formatChangeRate(33.3)).toBe('+33.3%');
    expect(formatChangeRate(-12.5)).toBe('-12.5%');
    expect(formatChangeRate(0)).toBe('0.0%');
  });

  it('shows -100.0% when the current amount is zero', () => {
    expect(formatChangeRate(-100)).toBe('-100.0%');
  });
});
