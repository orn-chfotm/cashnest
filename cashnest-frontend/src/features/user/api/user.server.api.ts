import 'server-only';
import { serverGet, type ServerResult } from '@/shared/api/server';
import type { Me } from '../types/user.types';

export async function fetchMe(): Promise<ServerResult<Me>> {
  return serverGet<Me>('/api/users/me');
}
