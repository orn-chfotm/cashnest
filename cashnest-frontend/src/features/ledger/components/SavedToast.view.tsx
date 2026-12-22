import type { SavedToast } from '../lib/savedToast';

interface SavedToastProps {
  toast: SavedToast | null;
  onClose: () => void;
}

// Minimal skeleton (red step): the toast is added in the green commit.
export function SavedToastView(_props: SavedToastProps) {
  return <div />;
}
