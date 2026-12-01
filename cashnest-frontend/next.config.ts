import type { NextConfig } from 'next';

const BE = process.env.BE_INTERNAL_URL;

const nextConfig: NextConfig = {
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
