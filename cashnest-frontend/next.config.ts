import type { NextConfig } from 'next';

const BE = process.env.BE_INTERNAL_URL;

const nextConfig: NextConfig = {
  agentRules: false, // do not generate AGENTS.md on next dev; agent rules live in CLAUDE.md and docs/
  turbopack: {
    rules: {
      '*.css': {
        loaders: ['@tailwindcss/turbopack'],
        as: '*.css',
      },
    },
  },
  // / 는 /calendar 로 임시(307) 이동한다. 쿼리(month, date)는 Next.js가 그대로 넘긴다.
  async redirects() {
    return [{ source: '/', destination: '/calendar', permanent: false }];
  },
  async rewrites() {
    return [{ source: '/api/:path*', destination: `${BE}/api/:path*` }];
  },
};

export default nextConfig;
