import type { FormErrors } from '@/shared/lib/formErrors';
import type {
  CategoryCreateRequest,
  CategoryIcon,
  CategoryType,
  CategoryUpdateRequest,
} from '../types/category.types';

export interface CategoryFormInput {
  name: string;
  color: string; // #RRGGBB, '' = 선택 안 함
  icon: CategoryIcon | '';
}

const NAME_MAX = 20; // BE: 앞뒤 공백을 제거한 이름에 @Size(max = 20)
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

// validateCategoryForm을 통과한 뒤에만 호출한다(색상과 아이콘이 선택된 상태).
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
