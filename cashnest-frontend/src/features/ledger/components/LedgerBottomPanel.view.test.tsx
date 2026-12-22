import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { LedgerBottomPanelView } from './LedgerBottomPanel.view';

afterEach(cleanup);

function setup() {
  const onRegister = vi.fn();
  const rendered = render(
    <LedgerBottomPanelView onRegister={onRegister}>
      <p>목록 내용</p>
    </LedgerBottomPanelView>,
  );
  return { ...rendered, onRegister };
}

const toggle = () => screen.getByRole('button', { name: /거래 목록 (펼치기|접기)/ });
const grip = () => screen.getByTestId('panel-grip');

function drag(from: number, to: number) {
  fireEvent.pointerDown(grip(), { clientY: from, pointerId: 1 });
  fireEvent.pointerUp(grip(), { clientY: to, pointerId: 1 });
}

describe('LedgerBottomPanelView (H12)', () => {
  it('starts collapsed with an expand button that tells the state', () => {
    setup();

    expect(toggle().getAttribute('aria-expanded')).toBe('false');
    expect(screen.getByRole('button', { name: '거래 목록 펼치기' })).toBeTruthy();
    expect(screen.getByText('목록 내용')).toBeTruthy();
  });

  it('expands with the button and collapses with the same button', () => {
    setup();

    fireEvent.click(toggle());
    expect(toggle().getAttribute('aria-expanded')).toBe('true');
    expect(screen.getByRole('button', { name: '거래 목록 접기' })).toBeTruthy();

    fireEvent.click(toggle());
    expect(toggle().getAttribute('aria-expanded')).toBe('false');
  });

  it('expands when the handle is dragged up by 40px or more', () => {
    setup();

    drag(500, 440);

    expect(toggle().getAttribute('aria-expanded')).toBe('true');
  });

  it('collapses when the handle is dragged down by 40px or more', () => {
    setup();
    fireEvent.click(toggle());

    drag(300, 360);

    expect(toggle().getAttribute('aria-expanded')).toBe('false');
  });

  it('ignores a short drag and keeps the state', () => {
    setup();

    drag(500, 480);

    expect(toggle().getAttribute('aria-expanded')).toBe('false');
  });

  it('does not collapse a collapsed panel by dragging down', () => {
    setup();

    drag(300, 400);

    expect(toggle().getAttribute('aria-expanded')).toBe('false');
  });

  it('has a register floating button named 거래 등록 that opens the create popup', () => {
    const { onRegister } = setup();

    fireEvent.click(screen.getByRole('button', { name: '거래 등록' }));

    expect(onRegister).toHaveBeenCalledTimes(1);
  });
});
