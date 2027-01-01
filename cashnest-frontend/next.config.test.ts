import { describe, expect, it } from 'vitest';
import nextConfig from './next.config';

describe('next.config redirects', () => {
  it('redirects / to /calendar temporarily (307, query is kept by Next.js)', async () => {
    expect(await nextConfig.redirects?.()).toEqual([{ source: '/', destination: '/calendar', permanent: false }]);
  });
});

describe('next.config experimental', () => {
  it('allows a 12mb body through the proxy, same as the BE max request size', () => {
    expect(nextConfig.experimental?.proxyClientMaxBodySize).toBe('12mb');
  });
});
