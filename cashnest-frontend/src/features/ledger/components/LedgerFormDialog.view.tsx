import type { CategoryOption, LedgerResponse } from '../types/ledger.types';

interface LedgerFormDialogBase {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  categories: CategoryOption[];
  today?: string; // Asia/Seoul today. Defaults to the current time
  onSaved?: (saved: LedgerResponse) => void;
  onDeleted?: () => void;
}

export type LedgerFormDialogProps =
  | (LedgerFormDialogBase & { mode: 'create'; initialDate?: string | null; ledger?: undefined })
  | (LedgerFormDialogBase & { mode: 'edit'; ledger: LedgerResponse; initialDate?: undefined });

// skeleton: not implemented yet
export function LedgerFormDialogView(props: LedgerFormDialogProps) {
  void props;
  return null;
}
