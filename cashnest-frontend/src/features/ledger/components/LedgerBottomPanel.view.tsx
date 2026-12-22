import type { ReactNode } from 'react';

interface LedgerBottomPanelProps {
  children: ReactNode;
  onRegister: () => void; // the floating + button
}

// Minimal skeleton (red step): the panel is added in the green commit.
export function LedgerBottomPanelView({ children }: LedgerBottomPanelProps) {
  return <div>{children}</div>;
}
