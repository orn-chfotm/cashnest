// docs/project/04-data-model.md section 4 palette (12). HEX is uppercase #RRGGBB.
export const CATEGORY_PALETTE = [
  { name: 'RED', label: '빨강', hex: '#EF4444' },
  { name: 'ORANGE', label: '주황', hex: '#F97316' },
  { name: 'YELLOW', label: '노랑', hex: '#EAB308' },
  { name: 'LIME', label: '연두', hex: '#84CC16' },
  { name: 'GREEN', label: '초록', hex: '#22C55E' },
  { name: 'TEAL', label: '청록', hex: '#14B8A6' },
  { name: 'SKY', label: '하늘', hex: '#0EA5E9' },
  { name: 'BLUE', label: '파랑', hex: '#3B82F6' },
  { name: 'INDIGO', label: '남색', hex: '#6366F1' },
  { name: 'PURPLE', label: '보라', hex: '#A855F7' },
  { name: 'PINK', label: '분홍', hex: '#EC4899' },
  { name: 'GRAY', label: '회색', hex: '#6B7280' },
] as const;

// Same-color check that ignores letter case (a stored HEX may be lowercase).
export function isSameColor(a: string, b: string): boolean {
  return a.toUpperCase() === b.toUpperCase();
}

function linearize(channel: number): number {
  const value = channel / 255;
  return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
}

// WCAG relative luminance of #RRGGBB.
function luminance(hex: string): number {
  const [r, g, b] = [1, 3, 5].map((start) => linearize(parseInt(hex.slice(start, start + 2), 16)));
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

// White icon when its contrast with the background is 3:1 or more, otherwise slate-900.
export function getIconColorOn(hex: string): 'light' | 'dark' {
  return 1.05 / (luminance(hex) + 0.05) >= 3 ? 'light' : 'dark';
}
