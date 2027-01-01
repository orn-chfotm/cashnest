import { describe, expect, it } from 'vitest';
import { AI_NOTICE_MESSAGE } from './aiNotice';

describe('AI_NOTICE_MESSAGE', () => {
  it('is the notice of the API contract (AI-09)', () => {
    expect(AI_NOTICE_MESSAGE).toBe('AI가 만든 참고 정보이며 재무 자문이 아닙니다.');
  });
});
