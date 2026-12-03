import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { federation } from '@module-federation/vite';

// CORS 대신 개발 서버 프록시를 쓴다: 브라우저는 같은 출처(3000)의 /api만 부르고, Vite가 8080으로 넘긴다.
const proxy = { '/api': 'http://localhost:8080' };

export default defineConfig({
  plugins: [
    react(),
    federation({
      name: 'shell',
      remotes: {
        courseMfe: {
          type: 'module',
          name: 'courseMfe',
          entry: 'http://localhost:3001/remoteEntry.js',
        },
        enrollmentMfe: {
          type: 'module',
          name: 'enrollmentMfe',
          entry: 'http://localhost:3002/remoteEntry.js',
        },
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
  build: { target: 'esnext' },
  server: { port: 3000, strictPort: true, proxy },
  preview: { port: 3000, strictPort: true, proxy },
});
