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
  async rewrites() {
    return [{ source: '/api/:path*', destination: `${BE}/api/:path*` }];
  },
};

export default nextConfig;
