import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { createCategory, updateCategory } from '../api/category.api';
import type { Category } from '../types/category.types';
import { CategoryEditorView } from './CategoryEditor.view';

const refresh = vi.fn();

vi.mock('next/navigation', () => ({ useRouter: () => ({ refresh }) }));
vi.mock('../api/category.api', () => ({
  createCategory: vi.fn(),
  updateCategory: vi.fn(),
  deleteCategory: vi.fn(),
}));
vi.mock('@/shared/api/handleRequestError', () => ({ handleRequestError: vi.fn() }));

const PALETTE_CATEGORY: Category = { id: 7, type: 'EXPENSE', name: '식비', color: '#F97316', icon: 'UTENSILS' };
const CUSTOM_CATEGORY: Category = { id: 8, type: 'EXPENSE', name: '여행', color: '#7A3E9D', icon: 'PLANE' };

const CUSTOM_ROW = '색상 직접 선택';
const SWATCH = /^색상 (?!직접 선택)/;

function swatches() {
  return screen.getAllByRole('button', { name: SWATCH });
}

function pressedSwatches() {
  return swatches().filter((button) => button.getAttribute('aria-pressed') === 'true');
}

function colorInput(container: HTMLElement) {
  return container.querySelector('input[type="color"]') as HTMLInputElement;
}

beforeEach(() => {
  vi.clearAllMocks();
});
afterEach(cleanup);

describe('CategoryEditorView name label', () => {
  it('connects a visible label to the name input through htmlFor and id', () => {
    const { container } = render(<CategoryEditorView type="EXPENSE" onClose={vi.fn()} />);

    const label = container.querySelector('label') as HTMLLabelElement;
    const input = screen.getByRole('textbox', { name: '카테고리 이름' });

    expect(label.textContent).toBe('카테고리 이름');
    expect(label.htmlFor).not.toBe('');
    expect(input.id).toBe(label.htmlFor);
    expect(screen.getByLabelText('카테고리 이름')).toBe(input);
    expect(input.hasAttribute('aria-label')).toBe(false);
  });

  it('puts the preview above the name label', () => {
    const { container } = render(<CategoryEditorView type="EXPENSE" onClose={vi.fn()} />);

    const label = container.querySelector('label') as HTMLLabelElement;
    const preview = container.querySelector('form > :first-child') as HTMLElement;

    expect(preview.contains(label)).toBe(false);
    expect(preview.compareDocumentPosition(label) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  });
});

describe('CategoryEditorView color palette (C6)', () => {
  it('shows the 12 palette swatches in order with Korean accessible names', () => {
    render(<CategoryEditorView type="EXPENSE" onClose={vi.fn()} />);

    expect(swatches().map((button) => button.getAttribute('aria-label'))).toEqual([
      '색상 빨강',
      '색상 주황',
      '색상 노랑',
      '색상 연두',
      '색상 초록',
      '색상 청록',
      '색상 하늘',
      '색상 파랑',
      '색상 남색',
      '색상 보라',
      '색상 분홍',
      '색상 회색',
    ]);
  });

  it('selects a swatch with one click and shows the selection', () => {
    render(<CategoryEditorView type="EXPENSE" onClose={vi.fn()} />);

    fireEvent.click(screen.getByRole('button', { name: '색상 파랑' }));

    expect(pressedSwatches().map((button) => button.getAttribute('aria-label'))).toEqual(['색상 파랑']);
    expect(screen.getByRole('button', { name: CUSTOM_ROW }).getAttribute('aria-pressed')).toBe('false');
  });

  it('shows the unselected color message on submit', async () => {
    render(<CategoryEditorView type="EXPENSE" onClose={vi.fn()} />);

    fireEvent.click(screen.getByRole('button', { name: '저장' }));

    expect(await screen.findByText('색상을 선택해주세요.')).toBeTruthy();
  });
});

describe('CategoryEditorView custom color (C2, C3, C4)', () => {
  it('marks only the swatch of a palette color as selected, not the custom row', () => {
    render(<CategoryEditorView type="EXPENSE" category={PALETTE_CATEGORY} onClose={vi.fn()} />);

    expect(pressedSwatches().map((button) => button.getAttribute('aria-label'))).toEqual(['색상 주황']);
    expect(screen.getByRole('button', { name: CUSTOM_ROW }).getAttribute('aria-pressed')).toBe('false');
  });

  it('matches a palette color regardless of letter case when opening', () => {
    render(<CategoryEditorView type="EXPENSE" category={{ ...PALETTE_CATEGORY, color: '#f97316' }} onClose={vi.fn()} />);

    expect(pressedSwatches().map((button) => button.getAttribute('aria-label'))).toEqual(['색상 주황']);
    expect(screen.getByRole('button', { name: CUSTOM_ROW }).getAttribute('aria-pressed')).toBe('false');
  });

  it('marks the custom row as selected and no swatch for a color outside the palette', () => {
    render(<CategoryEditorView type="EXPENSE" category={CUSTOM_CATEGORY} onClose={vi.fn()} />);

    expect(pressedSwatches()).toHaveLength(0);
    expect(screen.getByRole('button', { name: CUSTOM_ROW }).getAttribute('aria-pressed')).toBe('true');
  });

  it('sends the lowercase value of the native picker as uppercase in the request body', async () => {
    vi.mocked(createCategory).mockResolvedValue({ ...CUSTOM_CATEGORY, id: 9 });
    const { container } = render(<CategoryEditorView type="EXPENSE" onClose={vi.fn()} />);

    fireEvent.change(screen.getByRole('textbox', { name: '카테고리 이름' }), { target: { value: '여행' } });
    fireEvent.change(colorInput(container), { target: { value: '#7a3e9d' } });
    fireEvent.click(screen.getByRole('button', { name: '아이콘 PLANE' }));
    fireEvent.click(screen.getByRole('button', { name: '저장' }));

    await waitFor(() => expect(createCategory).toHaveBeenCalledTimes(1));
    expect(createCategory).toHaveBeenCalledWith({ type: 'EXPENSE', name: '여행', color: '#7A3E9D', icon: 'PLANE' });
    expect(screen.getByRole('button', { name: CUSTOM_ROW }).getAttribute('aria-pressed')).toBe('true');
  });

  it('puts the chosen swatch HEX in the update request', async () => {
    vi.mocked(updateCategory).mockResolvedValue(PALETTE_CATEGORY);
    render(<CategoryEditorView type="EXPENSE" category={CUSTOM_CATEGORY} onClose={vi.fn()} />);

    fireEvent.click(screen.getByRole('button', { name: '색상 파랑' }));
    fireEvent.click(screen.getByRole('button', { name: '저장' }));

    await waitFor(() => expect(updateCategory).toHaveBeenCalledTimes(1));
    expect(updateCategory).toHaveBeenCalledWith(8, { name: '여행', color: '#3B82F6', icon: 'PLANE' });
  });
});

describe('CategoryEditorView no HEX text (C11, C12)', () => {
  it('shows no text starting with # for a color outside the palette', () => {
    const { container } = render(<CategoryEditorView type="EXPENSE" category={CUSTOM_CATEGORY} onClose={vi.fn()} />);

    expect(screen.queryByText(/#7A3E9D/i)).toBeNull();
    expect(container.textContent).not.toMatch(/#[0-9A-Fa-f]{3,6}/);
    expect(container.textContent).not.toMatch(/대비|slate|흰색/);
  });

  it('shows no HEX text for a palette color either', () => {
    const { container } = render(<CategoryEditorView type="EXPENSE" category={PALETTE_CATEGORY} onClose={vi.fn()} />);

    expect(container.textContent).not.toMatch(/#[0-9A-Fa-f]{3,6}/);
  });
});

describe('CategoryEditorView BE details (C5)', () => {
  it('shows a color detail from a 400 under the color area', async () => {
    const { AxiosError } = await import('axios');
    vi.mocked(updateCategory).mockRejectedValue(
      new AxiosError('failed', 'ERR_BAD_REQUEST', undefined, undefined, {
        status: 400,
        data: {
          code: 'INVALID_INPUT',
          message: '입력값이 올바르지 않습니다.',
          details: [{ field: 'color', reason: '색상 형식이 올바르지 않습니다.' }],
        },
      } as never),
    );
    render(<CategoryEditorView type="EXPENSE" category={CUSTOM_CATEGORY} onClose={vi.fn()} />);

    fireEvent.click(screen.getByRole('button', { name: '저장' }));

    expect(await screen.findByText('색상 형식이 올바르지 않습니다.')).toBeTruthy();
  });
});
