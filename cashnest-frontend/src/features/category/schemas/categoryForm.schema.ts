import type { FormErrors } from '@/shared/lib/formErrors';
import type {
  CategoryCreateRequest,
  CategoryIcon,
  CategoryType,
  CategoryUpdateRequest,
} from '../types/category.types';

export interface CategoryFormInput {
  name: string;
  color: string; // #RRGGBB, '' = not selected
  icon: CategoryIcon | '';
}

const NAME_MAX = 20; // BE: @Size(max = 20) on the trimmed name
const COLOR_PATTERN = /^#[0-9A-F]{6}$/;

export function validateCategoryForm(values: CategoryFormInput): FormErrors<CategoryFormInput> {
  const errors: FormErrors<CategoryFormInput> = {};
  const name = values.name.trim();

  if (name === '') {
    errors.name = '카테고리 이름을 입력해주세요.';
  } else if (name.length > NAME_MAX) {
    errors.name = `카테고리 이름은 ${NAME_MAX}자 이하로 입력해주세요.`;
  }
  if (values.color === '') {
    errors.color = '색상을 선택해주세요.';
  } else if (!COLOR_PATTERN.test(values.color.toUpperCase())) {
    errors.color = '색상 형식이 올바르지 않습니다.';
  }
  if (values.icon === '') {
    errors.icon = '아이콘을 선택해주세요.';
  }
  return errors;
}

// Call only after validateCategoryForm passed (color and icon are selected).
export function toCategoryCreateRequest(type: CategoryType, values: CategoryFormInput): CategoryCreateRequest {
  return { type, ...toCategoryUpdateRequest(values) };
}

export function toCategoryUpdateRequest(values: CategoryFormInput): CategoryUpdateRequest {
  return {
    name: values.name.trim(),
    color: values.color.toUpperCase(),
    icon: values.icon as CategoryIcon,
  };
}
