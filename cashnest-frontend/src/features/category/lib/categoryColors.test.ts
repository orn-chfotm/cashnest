import { describe, expect, it } from 'vitest';
import { CATEGORY_COLORS } from './categoryColors';

// docs/project/04-data-model.md section 4 color codes (12)
const DOCUMENTED_COLORS = [
  'RED',
  'ORANGE',
  'YELLOW',
  'LIME',
  'GREEN',
  'TEAL',
  'SKY',
  'BLUE',
  'INDIGO',
  'PURPLE',
  'PINK',
  'GRAY',
];

describe('CATEGORY_COLORS (F10, D4)', () => {
  it('has exactly the 12 documented color codes in the documented order', () => {
    expect(Object.keys(CATEGORY_COLORS)).toEqual(DOCUMENTED_COLORS);
  });

  it('maps every code to a non-empty class string and no two codes share one', () => {
    const values = Object.values(CATEGORY_COLORS);

    values.forEach((value) => expect(value.trim().length).toBeGreaterThan(0));
    expect(new Set(values).size).toBe(DOCUMENTED_COLORS.length);
  });
});
