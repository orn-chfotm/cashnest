import type { Category, CategoryType } from '../types/category.types';

interface CategoryPickerProps {
  type: CategoryType;
  selectedId: number | null;
  onSelect: (category: Category) => void;
  onClose: () => void; // back to the form without choosing
}

// skeleton: not implemented yet
export function CategoryPickerView(props: CategoryPickerProps) {
  void props;
  return null;
}
