import { describe, expect, it } from 'vitest';
import { CATEGORY_PALETTE, getIconColorOn } from './categoryColors';

// docs/project/04-data-model.md section 4 palette (12): name and HEX
const DOCUMENTED_PALETTE = [
  ['RED', '#EF4444'],
  ['ORANGE', '#F97316'],
  ['YELLOW', '#EAB308'],
  ['LIME', '#84CC16'],
  ['GREEN', '#22C55E'],
  ['TEAL', '#14B8A6'],
  ['SKY', '#0EA5E9'],
  ['BLUE', '#3B82F6'],
  ['INDIGO', '#6366F1'],
  ['PURPLE', '#A855F7'],
  ['PINK', '#EC4899'],
  ['GRAY', '#6B7280'],
];

describe('CATEGORY_PALETTE (F10)', () => {
  it('has exactly the 12 documented names and uppercase HEX values in the documented order', () => {
    expect(CATEGORY_PALETTE.map((color) => [color.name, color.hex])).toEqual(DOCUMENTED_PALETTE);
  });

  it('has a non-empty Korean label for every color', () => {
    CATEGORY_PALETTE.forEach((color) => expect(color.label.trim().length).toBeGreaterThan(0));
  });
});

describe('getIconColorOn (C7)', () => {
  it('returns dark on white', () => {
    expect(getIconColorOn('#FFFFFF')).toBe('dark');
  });

  it('returns light on black', () => {
    expect(getIconColorOn('#000000')).toBe('light');
  });

  it('returns light on blue (#3B82F6)', () => {
    expect(getIconColorOn('#3B82F6')).toBe('light');
  });

  it('returns dark on yellow (#EAB308)', () => {
    expect(getIconColorOn('#EAB308')).toBe('dark');
  });

  it('is case-insensitive', () => {
    expect(getIconColorOn('#eab308')).toBe('dark');
  });
});
