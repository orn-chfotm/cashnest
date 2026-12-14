import 'server-only';
import type { ServerResult } from '@/shared/api/server';
import type { Me } from '../types/user.types';

// skeleton: behavior is implemented after the test review
export async function fetchMe(): Promise<ServerResult<Me>> {
  return { ok: false, status: 0, error: { code: '', message: '', details: [] } };
}
