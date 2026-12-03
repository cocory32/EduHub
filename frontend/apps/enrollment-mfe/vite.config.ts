import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { federation } from '@module-federation/vite';

// CORS 대신 개발 서버 프록시를 쓴다: 브라우저는 같은 출처(3002)의 /api만 부르고, Vite가 8080으로 넘긴다.
const proxy = { '/api': 'http://localhost:8080' };

export default defineConfig(({ mode }) => ({
  plugins: [
    react(),
    federation({
      name: 'enrollmentMfe',
      filename: 'remoteEntry.js',
      exposes: {
        './EnrollButton': './src/components/EnrollButton.tsx',
        './MyEnrollmentsPage': './src/pages/MyEnrollmentsPage.tsx',
        './RosterPage': './src/pages/RosterPage.tsx',
      },
      shared: {
        react: { singleton: true, requiredVersion: '^18.0.0' },
        'react-dom': { singleton: true, requiredVersion: '^18.0.0' },
        'react-router-dom': { singleton: true },
        '@mui/material': { singleton: true },
        '@emotion/react': { singleton: true },
        '@eduhub/api-client': { singleton: true },
      },
      dts: false,
    }),
  ],
  base: mode === 'deploy' ? '/mfe/enrollment/' : '/',
  build: { target: 'esnext' },
  server: { port: 3002, strictPort: true, proxy },
  preview: { port: 3002, strictPort: true, proxy },
}));
