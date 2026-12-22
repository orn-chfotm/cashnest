import type { TagSuggestion } from '../types/ledger.types';

export const TAG_MAX_COUNT = 10; // BE: tags @Size(max = 10)
export const TAG_MAX_LENGTH = 20; // BE: tags 각 요소에 @Size(max = 20)
export const TAG_PATTERN = /^[가-힣A-Za-z0-9]+$/; // BE: tags 각 요소에 @Pattern

export const normalizeTag = (input: string) => input.normalize('NFC').trim();

export const isSameTag = (a: string, b: string) => normalizeTag(a).toLowerCase() === normalizeTag(b).toLowerCase();

export function validateTag(input: string, tags: string[]): string | undefined {
  const tag = normalizeTag(input);
  if (tag === '') return '태그를 입력해주세요.';
  if (tag.length > TAG_MAX_LENGTH) return `태그는 ${TAG_MAX_LENGTH}자 이하로 입력해주세요.`;
  if (!TAG_PATTERN.test(tag)) return '태그는 한글, 영문, 숫자만 입력할 수 있습니다.';
  if (tags.some((item) => isSameTag(item, tag))) return '이미 추가한 태그입니다.';
  if (tags.length >= TAG_MAX_COUNT) return `태그는 ${TAG_MAX_COUNT}개까지 입력할 수 있습니다.`;
  return undefined;
}

// '새로 만들기': 규칙을 통과하고 같은 이름(대소문자 무시)의 기존 태그가 없다
export const canCreateTag = (input: string, tags: string[], suggestions: TagSuggestion[]) =>
  validateTag(input, tags) === undefined && !suggestions.some((item) => isSameTag(item.name, input));
